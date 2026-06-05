package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * VnPayGateway — implementation chuẩn theo spec VNPAY 2.1.0.
 *
 * WHY @Component thay vì @Service?
 * -> Đây là infrastructure adapter (gateway adapter), không phải business service.
 *    Quy ước team: @Service cho domain logic, @Component cho adapter/strategy.
 *
 * WHY tách khỏi VnPayService cũ?
 * -> VnPayService cũ chỉ có createPaymentUrl + validateSignature (raw hash).
 *    Gateway này tự lo cả parse callback → trả PaymentVerification chuẩn,
 *    business side không cần biết format "vnp_*" gì cả.
 *
 * Spec reference: https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html
 */
@Component
@Slf4j
public class VnPayGateway implements PaymentGateway {

    // ── Config injection ──────────────────────────────────────────────────────
    @Value("${app.vnpay.tmn-code}")
    private String tmnCode;

    @Value("${app.vnpay.hash-secret}")
    private String hashSecret;

    @Value("${app.vnpay.base-url}")
    private String baseUrl;

    @Value("${app.vnpay.payment-return-url}")
    private String returnUrl;

    // WHY timezone GMT+7 explicit cho VNPAY datetime?
    // -> Spec VNPAY yêu cầu vnp_CreateDate/vnp_ExpireDate theo giờ Việt Nam.
    //    Nếu server deploy ở Singapore (UTC+8) hoặc UTC → giờ lệch → VNPAY
    //    có thể reject hoặc expire sai thời điểm. Hardcode ZoneId cho an toàn.
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final int PAYMENT_TIMEOUT_MIN = 15;

    @PostConstruct
    void validateConfig() {
        // Fail fast ngay lúc startup nếu thiếu config — tránh user bấm thanh toán
        // mới biết miss env var. Log warn thay vì throw để dev local chạy được
        // không cần VNPAY (nhưng sẽ fail khi thực sự gọi createCheckout).
        if (tmnCode == null || tmnCode.isBlank() || hashSecret == null || hashSecret.isBlank()) {
            log.warn("VNPAY config missing — gateway will throw at runtime when used");
        }
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.VNPAY;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CREATE CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    public PaymentInitResult createCheckout(PaymentInitRequest req) {
        ensureConfigured();

        if (req.amount() <= 0) {
            throw new BusinessException("Số tiền phải > 0");
        }
        // VNPAY chỉ chấp nhận VND. Currency khác → caller chọn sai gateway.
        if (req.currency() != null && !"VND".equalsIgnoreCase(req.currency())) {
            throw new BusinessException("VNPAY chỉ hỗ trợ VND, không hỗ trợ: " + req.currency());
        }

        // VNPAY yêu cầu amount × 100 (đơn vị: 1/100 VND)
        long amountForGateway = req.amount() * 100L;

        LocalDateTime now = LocalDateTime.now(VN_ZONE);
        String createDate = now.format(DATE_FMT);
        String expireDate = now.plusMinutes(PAYMENT_TIMEOUT_MIN).format(DATE_FMT);

        Map<String, String> params = new HashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", tmnCode);
        params.put("vnp_Amount", String.valueOf(amountForGateway));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", req.orderId());
        params.put("vnp_OrderInfo", safeDescription(req));
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", req.locale() != null ? req.locale() : "vn");
        params.put("vnp_ReturnUrl", returnUrl);
        params.put("vnp_IpAddr", normalizeIp(req.clientIp()));
        params.put("vnp_CreateDate", createDate);
        params.put("vnp_ExpireDate", expireDate);

        String query = VnPayLibrary.hashAllFields(params, hashSecret);
        String paymentUrl = baseUrl + "?" + query;

        log.info("VNPAY checkout: orderId={}, amount={} VND, expireAt={}",
                req.orderId(), req.amount(), expireDate);
        return PaymentInitResult.of(PaymentProvider.VNPAY, paymentUrl);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // VERIFY CALLBACK / IPN
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * Verify HMAC-SHA512 + parse response.
     *
     * WHY check signature TRƯỚC mọi business logic?
     * -> Signature sai = caller giả mạo. KHÔNG được leak bất cứ info gì
     *    (kể cả "orderId not found") vì attacker dùng nó để probe DB.
     *    Return INVALID generic message — sau đó controller có thể log
     *    raw params cho admin debug.
     */
    @Override
    public PaymentVerification verifyCallback(Map<String, String> rawParams) {
        if (rawParams == null || rawParams.isEmpty()) {
            return PaymentVerification.invalid("Empty callback payload");
        }

        String orderId = rawParams.get("vnp_TxnRef");
        String secureHash = rawParams.get("vnp_SecureHash");
        String responseCode = rawParams.get("vnp_ResponseCode");
        String txnStatus = rawParams.get("vnp_TransactionStatus");
        String txnNo = rawParams.get("vnp_TransactionNo");
        String amountStr = rawParams.get("vnp_Amount");

        if (orderId == null || secureHash == null || responseCode == null) {
            return PaymentVerification.invalid("Missing required VNPAY parameters");
        }

        // Verify HMAC-SHA512 — CRITICAL
        if (!VnPayLibrary.validateSignature(rawParams, secureHash, hashSecret)) {
            log.warn("VNPAY callback INVALID SIGNATURE: orderId={}", orderId);
            return PaymentVerification.invalid("Invalid VNPAY signature");
        }

        // Parse amount: VNPAY gửi amount × 100, chia lại để compare với invoice
        Long paidAmount = null;
        if (amountStr != null) {
            try {
                paidAmount = Long.parseLong(amountStr) / 100L;
            } catch (NumberFormatException ex) {
                return PaymentVerification.invalid("Invalid amount format: " + amountStr);
            }
        }

        // Map raw response code → normalized Outcome
        // WHY check cả responseCode + transactionStatus?
        // -> VNPAY spec: thanh toán thực sự thành công khi CẢ HAI = "00".
        //    Chỉ check 1 cái có thể miss case "payment authorized nhưng capture fail".
        if ("00".equals(responseCode) && "00".equals(txnStatus)) {
            return PaymentVerification.success(orderId, txnNo,
                    paidAmount != null ? paidAmount : 0L, responseCode);
        }
        if ("24".equals(responseCode)) {
            return PaymentVerification.cancelled(orderId, responseCode);
        }
        return PaymentVerification.failed(orderId, responseCode,
                "Payment failed with code: " + responseCode);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private void ensureConfigured() {
        if (tmnCode == null || tmnCode.isBlank() || hashSecret == null || hashSecret.isBlank()) {
            throw new BusinessException("VNPAY chưa được cấu hình. Vui lòng liên hệ admin.");
        }
    }

    /**
     * WHY normalize description?
     * -> VNPAY gioi han vnp_OrderInfo 255 ky tu va doi hoi encoding khop giua
     *    ben gui (caller) va ben verify hash (VNPAY server). Cac ky tu non-ASCII
     *    nhu em-dash "—" U+2014 thuong gay loi "Sai chu ky" vi:
     *      - JVM URLEncoder voi UTF-8 encode "—" → "%E2%80%94"
     *      - VNPAY parser co the decode khac → hash mismatch
     *    Strip non-ASCII = safest: ASCII chars URL-encoding deterministic 100%.
     *
     * WHY chap nhan mat thong tin tieng Viet (vd dau)?
     * -> vnp_OrderInfo chi hien thi tren UI VNPAY, khong la part of business
     *    logic. User van thay "Thanh toan goi Pro" thay vi "Thanh toán gói Pro"
     *    — chap nhan duoc. Doi lai signature on dinh.
     */
    private String safeDescription(PaymentInitRequest req) {
        String desc = req.description();
        if (desc == null || desc.isBlank()) {
            return "Thanh toan don hang " + req.orderId();
        }
        // WHY whitelist [A-Za-z0-9 space hyphen] thay vi blacklist [^\x20-\x7E]?
        // -> Blacklist cu CHI strip non-ASCII, nhung "(" ")" ":" "/" "+" ... van
        //    nam trong dai ASCII in duoc (0x20-0x7E) nen LOT qua. VNPAY encode/parse
        //    cac ky tu nay khac JVM URLEncoder -> hashData 2 ben lech -> "Sai chu ky".
        //    Day chinh la bug top-up: description "... slot (15 days prorated)" co "()".
        // -> Whitelist chi giu chu-so + space + hyphen = tap ky tu VNPAY chac chan
        //    chap nhan trong vnp_OrderInfo. An toan tuyet doi cho moi loai thanh toan.
        String safe = java.text.Normalizer.normalize(desc, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "") // bo dau tieng Viet
                .replaceAll("[^A-Za-z0-9 -]", " ")                   // ky tu la -> space
                .replaceAll("\\s+", " ")                             // gom space lien tiep
                .trim();
        return safe.length() > 255 ? safe.substring(0, 255) : safe;
    }

    /**
     * WHY fallback 127.0.0.1 khi IP null?
     * -> VNPAY bắt buộc field vnp_IpAddr, gửi null = signature fail. Trong cron
     *    job hoặc test không có HttpServletRequest, dùng loopback an toàn.
     */
    private String normalizeIp(String ip) {
        if (ip == null || ip.isBlank()) return "127.0.0.1";
        // X-Forwarded-For có thể chứa nhiều IP: "client, proxy1, proxy2"
        return ip.contains(",") ? ip.split(",")[0].trim() : ip;
    }
}
