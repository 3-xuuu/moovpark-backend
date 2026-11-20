package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TransactionQueryable;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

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
public class VnPayGateway implements PaymentGateway, TransactionQueryable {

    // ── Config injection ──────────────────────────────────────────────────────
    @Value("${app.vnpay.tmn-code}")
    private String tmnCode;

    @Value("${app.vnpay.hash-secret}")
    private String hashSecret;

    @Value("${app.vnpay.base-url}")
    private String baseUrl;

    @Value("${app.vnpay.payment-return-url}")
    private String returnUrl;

    @Value("${app.vnpay.api-url}")
    private String apiUrl;

    // Chặn cứng khi chữ ký response querydr lệch (default false — xem application.yml).
    @Value("${app.vnpay.reconcile-require-valid-signature:false}")
    private boolean requireValidQuerySignature;

    // RestClient riêng cho Merchant Web API — build 1 lần ở @PostConstruct.
    private RestClient apiClient;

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

        // Build RestClient cho querydr với timeout rõ ràng.
        // WHY set timeout? -> Tránh treo thread vô hạn nếu Merchant API VNPAY chậm/
        //    không phản hồi. Đối soát là tác vụ nền, không được giữ connection mãi.
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.apiClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.VNPAY;
    }

    /** VNPAY chỉ thu VND — đơn ngoại tệ phải qua SettlementConverter trước (xem createCheckout). */
    @Override
    public boolean acceptsCurrency(String currency) {
        return currency == null || "VND".equalsIgnoreCase(currency);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CREATE CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    public PaymentInitResult createCheckout(PaymentInitRequest req) {
        ensureConfigured();

        if (req.amount() <= 0) {
            throw new BusinessException("Amount must be > 0");
        }
        // VNPAY chỉ chấp nhận VND. Currency khác → caller chọn sai gateway.
        if (req.currency() != null && !"VND".equalsIgnoreCase(req.currency())) {
            throw new BusinessException("VNPAY only supports VND, not: " + req.currency());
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
        // Người mua từ site khác MoovOS (Talent Lite) có URL quay về riêng; không có thì dùng URL cấu hình.
        params.put("vnp_ReturnUrl", req.returnUrl() != null && !req.returnUrl().isBlank() ? req.returnUrl() : returnUrl);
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

        // Parse amount: VNPAY gửi amount × 100, đưa về VND để compare với invoice.
        Long paidAmount = null;
        if (amountStr != null) {
            try {
                long raw = Long.parseLong(amountStr);
                // WHY ceil-division thay vì raw / 100?
                // -> GD hợp lệ VNPAY LUÔN gửi (VND × 100) ⇒ chia hết 100. Nếu số
                //    tiền bị can thiệp ở 2 chữ số cuối (SIT "sai số tiền" gửi
                //    120833388), phép chia-nguyên /100 NUỐT phần lẻ → 1208333 =
                //    đúng invoice → amount-check tưởng khớp ⇒ lọt RspCode 02 thay
                //    vì 04. Làm tròn LÊN: mọi phần dư đẩy kết quả lệch ≥1 VND so
                //    invoice ⇒ verifyAmount chắc chắn bắt. Bội số của 100 giữ
                //    nguyên giá trị, GD hợp lệ không bị ảnh hưởng.
                paidAmount = Math.floorDiv(raw + 99L, 100L);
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
    // QUERYDR — ĐỐI SOÁT CHỦ ĐỘNG (Merchant Web API, server-to-server)
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * vnp_Command=querydr — hỏi VNPAY kết cục thật của 1 giao dịch.
     *
     * Spec hash REQUEST (pipe-join, KHÔNG url-encode — khác hẳn luồng pay):
     *   requestId|version|command|tmnCode|txnRef|transactionDate|createDate|ipAddr|orderInfo
     *
     * WHY trả PaymentVerification.invalid() (không phải failed) khi query không
     * xác định được? -> INVALID = "không đổi trạng thái invoice". An toàn: đối soát
     * lỗi KHÔNG được vô tình đánh dấu FAILED 1 đơn user đang trả dở.
     */
    @Override
    public PaymentVerification queryTransaction(String orderId, LocalDateTime originalTxnDate, String clientIp,
                                                  String providerOrderRef) {
        // providerOrderRef: khong dung — vnp_TxnRef (orderId) da la dinh danh
        // day du cho querydr, VNPAY khong co khai niem session rieng nhu Stripe.
        ensureConfigured();

        String requestId = UUID.randomUUID().toString().replace("-", "");
        String createDate = LocalDateTime.now(VN_ZONE).format(DATE_FMT);
        // vnp_TransactionDate = thời điểm tạo giao dịch gốc, PHẢI khớp giờ VN đã gửi
        // lúc createCheckout (gateway hardcode VN_ZONE). invoice.createdAt lưu theo
        // wall-clock zone hệ thống → nếu server chạy UTC sẽ lệch 7h → VNPAY báo
        // "không tìm thấy GD". Quy về VN cùng-instant cho khớp tuyệt đối.
        String txnDate = (originalTxnDate != null)
                ? originalTxnDate.atZone(ZoneId.systemDefault())
                        .withZoneSameInstant(VN_ZONE).toLocalDateTime().format(DATE_FMT)
                : LocalDateTime.now(VN_ZONE).format(DATE_FMT);
        String orderInfo = "Query transaction " + orderId;
        String ipAddr = normalizeIp(clientIp);

        // Hash data theo đúng thứ tự field spec querydr.
        String hashData = String.join("|",
                requestId, "2.1.0", "querydr", tmnCode, orderId,
                txnDate, createDate, ipAddr, orderInfo);
        String secureHash = VnPayLibrary.hmacSHA512(hashSecret, hashData);

        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", "2.1.0");
        body.put("vnp_Command", "querydr");
        body.put("vnp_TmnCode", tmnCode);
        body.put("vnp_TxnRef", orderId);
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionDate", txnDate);
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", ipAddr);
        body.put("vnp_SecureHash", secureHash);

        try {
            JsonNode res = apiClient.post()
                    .uri(apiUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            if (res == null) {
                return PaymentVerification.invalid("querydr: empty response");
            }
            return parseQueryResponse(orderId, res);
        } catch (Exception ex) {
            // Lỗi mạng/timeout/parse → KHÔNG đổi trạng thái, để IPN hoặc lần sau xử lý.
            log.error("querydr call failed: orderId={}", orderId, ex);
            return PaymentVerification.invalid("querydr error: " + ex.getMessage());
        }
    }

    /**
     * Parse + verify chữ ký response querydr → PaymentVerification.
     *
     * vnp_ResponseCode = trạng thái xử lý của LỆNH QUERY (00 = query OK, 91 = không
     *   thấy GD, 94 = trùng request...). KHÁC vnp_TransactionStatus = kết quả THẬT
     *   của giao dịch (00 = thành công, 24 = huỷ).
     */
    private PaymentVerification parseQueryResponse(String orderId, JsonNode res) {
        String responseCode = text(res, "vnp_ResponseCode");
        String txnStatus = text(res, "vnp_TransactionStatus");
        String txnNo = text(res, "vnp_TransactionNo");
        String message = text(res, "vnp_Message");
        String amountStr = text(res, "vnp_Amount");

        // Verify chữ ký response (defence-in-depth; có toggle strict).
        if (!verifyQuerySignature(res)) {
            if (requireValidQuerySignature) {
                log.warn("querydr response signature INVALID (strict mode reject): orderId={}", orderId);
                return PaymentVerification.invalid("querydr: invalid response signature");
            }
            log.warn("querydr response signature mismatch (lenient: trust TLS, proceed): orderId={}", orderId);
        }

        // Lệnh query không thành công → chưa xác định, giữ nguyên invoice.
        if (!"00".equals(responseCode)) {
            log.info("querydr inconclusive: orderId={}, responseCode={}, msg={}", orderId, responseCode, message);
            return PaymentVerification.invalid("querydr responseCode=" + responseCode + ": " + message);
        }

        Long paidAmount = null;
        if (amountStr != null && !amountStr.isBlank()) {
            try {
                // Ceil-division: xem chú thích verifyCallback. Giữ tamper-detection
                // đồng nhất cho cả luồng IPN lẫn đối soát querydr.
                paidAmount = Math.floorDiv(Long.parseLong(amountStr) + 99L, 100L);
            } catch (NumberFormatException ignore) { /* để null, caller skip amount-check */ }
        }

        // Query OK → quyết theo trạng thái GIAO DỊCH thật.
        if ("00".equals(txnStatus)) {
            return PaymentVerification.success(orderId, txnNo, paidAmount != null ? paidAmount : 0L, txnStatus);
        }
        if ("24".equals(txnStatus)) {
            return PaymentVerification.cancelled(orderId, txnStatus);
        }
        return PaymentVerification.failed(orderId, txnStatus, "querydr txnStatus=" + txnStatus);
    }

    /**
     * Verify HMAC response querydr. Hash data theo thứ tự field spec 2.1.0.
     * WHY tách field promo ra ngoài? -> vnp_PromotionCode/Amount optional, nhiều
     * giao dịch không có → đưa vào hash dễ lệch. Build với chuỗi rỗng nếu thiếu.
     */
    private boolean verifyQuerySignature(JsonNode res) {
        String received = text(res, "vnp_SecureHash");
        if (received == null || received.isBlank()) return false;

        String hashData = String.join("|",
                nz(text(res, "vnp_ResponseId")),
                nz(text(res, "vnp_Command")),
                nz(text(res, "vnp_ResponseCode")),
                nz(text(res, "vnp_Message")),
                nz(text(res, "vnp_TmnCode")),
                nz(text(res, "vnp_TxnRef")),
                nz(text(res, "vnp_Amount")),
                nz(text(res, "vnp_BankCode")),
                nz(text(res, "vnp_PayDate")),
                nz(text(res, "vnp_TransactionNo")),
                nz(text(res, "vnp_TransactionType")),
                nz(text(res, "vnp_TransactionStatus")),
                nz(text(res, "vnp_OrderInfo")));
        String computed = VnPayLibrary.hmacSHA512(hashSecret, hashData);
        return computed.equalsIgnoreCase(received);
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    private String nz(String s) { return s == null ? "" : s; }

    // ──────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private void ensureConfigured() {
        if (tmnCode == null || tmnCode.isBlank() || hashSecret == null || hashSecret.isBlank()) {
            throw new BusinessException("VNPAY is not configured. Please contact an admin.");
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
