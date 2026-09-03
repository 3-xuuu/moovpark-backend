package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import com.moovpark.moovparkbackend.utils.VnPayLibrary;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * VnPayTuitionGateway — thu HỌC PHÍ qua tài khoản merchant VNPAY RIÊNG của từng
 * center (song song {@link PayOsGateway}, center tự chọn dùng cái nào).
 *
 * <h3>WHY tách hẳn khỏi {@link VnPayGateway} dù cùng nói chuyện với VNPAY?</h3>
 * {@link VnPayGateway} là merchant CỦA MOOVPARK cho subscription: {@code tmnCode}
 * và {@code hashSecret} đến từ {@code @Value} — MỘT bộ cho toàn hệ thống, nạp lúc
 * Spring khởi động. Class này là merchant CỦA TỪNG CENTER: mỗi center một hợp đồng
 * VNPAY riêng, credential nằm trong DB đã mã hoá và chỉ biết được lúc runtime.
 * Gộp hai thứ vào một class thì hoặc phải nhét field per-tenant vào một bean
 * singleton (nguy hiểm: dữ liệu tenant này rò sang request của tenant kia), hoặc
 * phải làm credential nullable ở khắp nơi. Quan trọng hơn:
 * {@link com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver}
 * gom bean bằng {@code List<PaymentGateway>}; nếu class này cũng implements
 * {@code PaymentGateway} thì Spring sẽ lặng lẽ đưa cổng thu học phí của một center
 * vào danh sách cổng thu subscription của MoovPark.
 *
 * <h3>KHÁC BIỆT PHẢI NHỚ so với PayOS</h3>
 * <ul>
 *   <li><b>Đơn vị tiền:</b> VNPAY yêu cầu {@code vnp_Amount = VND × 100}. PayOS nhận
 *       VND nguyên. Sai chỗ này là thu gấp/lẻ 100 lần.</li>
 *   <li><b>Webhook:</b> VNPAY gọi IPN bằng <b>GET + query params</b>, không phải POST
 *       JSON như PayOS. Controller phải đẩy vào đây một {@code Map<String,String>}.</li>
 *   <li><b>Không có QR/paymentLinkId:</b> luồng VNPAY chỉ trả URL redirect, nên
 *       {@code qrCode} và {@code paymentLinkId} trong kết quả luôn null. FE đang xử
 *       lý null cho 2 field này rồi (PayOS cũng có thể thiếu qrCode).</li>
 * </ul>
 */
@Component
@Slf4j
public class VnPayTuitionGateway implements TuitionPaymentGateway {

    /** Mã merchant VNPAY của center — KHÔNG nhạy cảm, lưu plaintext ở cột {@code client_id}. */
    static final String KEY_TMN_CODE = "tmnCode";
    /** Khoá ký HMAC-SHA512 — nhạy cảm, nằm trong blob {@code credentials_enc}. */
    static final String KEY_HASH_SECRET = "hashSecret";

    /**
     * Endpoint cổng thanh toán VNPAY (sandbox vs production).
     *
     * <p><b>WHY dùng chung config toàn hệ thống mà không per-tenant?</b> Đây là địa
     * chỉ của VNPAY, không phải thông tin của center. Mọi merchant VNPAY đều bấm
     * vào cùng một URL; cái phân biệt tenant là {@code vnp_TmnCode} + chữ ký.</p>
     */
    @Value("${app.vnpay.base-url}")
    private String baseUrl;

    /** Spec VNPAY yêu cầu thời gian theo giờ Việt Nam — mirror VnPayGateway. */
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final int PAYMENT_TIMEOUT_MIN = 15;

    /**
     * VNPAY bắt buộc có {@code vnp_IpAddr}. Luồng thu học phí tạo link ở tầng
     * service (không cầm HttpServletRequest) nên không có IP của phụ huynh; dùng
     * IP loopback của chính máy chủ — VNPAY chấp nhận, và trường này không tham
     * gia quyết định kết quả giao dịch.
     */
    private static final String FALLBACK_IP = "127.0.0.1";

    @Override
    public TuitionPaymentProvider provider() {
        return TuitionPaymentProvider.VNPAY;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CREATE CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    public TuitionCheckoutResult createCheckout(TuitionCheckoutRequest request, Map<String, String> credentials) {
        Creds creds = readCredentials(credentials);

        if (request.amount() == null || request.amount() <= 0) {
            throw new BusinessException("Số tiền phải > 0");
        }
        if (request.orderCode() == null) {
            throw new BusinessException("Thiếu mã đơn (orderCode)");
        }

        LocalDateTime now = LocalDateTime.now(VN_ZONE);

        Map<String, String> params = new HashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", creds.tmnCode());
        // VND × 100 — khác PayOS (VND nguyên). Xem javadoc class.
        params.put("vnp_Amount", String.valueOf(request.amount() * 100L));
        params.put("vnp_CurrCode", "VND");
        // orderCode là id số của TuitionPaymentIntent → chuỗi số thuần, thoả yêu cầu
        // "vnp_TxnRef alphanumeric" của VNPAY mà không cần biến đổi gì.
        params.put("vnp_TxnRef", String.valueOf(request.orderCode()));
        params.put("vnp_OrderInfo", safeOrderInfo(request.description()));
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", request.returnUrl());
        params.put("vnp_IpAddr", FALLBACK_IP);
        params.put("vnp_CreateDate", now.format(DATE_FMT));
        params.put("vnp_ExpireDate", now.plusMinutes(PAYMENT_TIMEOUT_MIN).format(DATE_FMT));

        String query = VnPayLibrary.hashAllFields(params, creds.hashSecret());
        String checkoutUrl = baseUrl + "?" + query;

        log.info("VNPAY tuition checkout: orderCode={}, amount={} VND, tmnCode={}",
                request.orderCode(), request.amount(), creds.tmnCode());

        // qrCode/paymentLinkId = null: luồng pay của VNPAY không trả 2 thứ này.
        return new TuitionCheckoutResult(checkoutUrl, null, request.orderCode(), null);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // VERIFY IPN
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * VNPAY gửi IPN bằng GET query params. Controller gom thành Map rồi truyền
     * xuống đây qua tham số {@code Object rawPayload} của interface.
     *
     * <p><b>WHY verify chữ ký bằng hashSecret CỦA CENTER, không phải của MoovPark?</b>
     * IPN này là của hợp đồng merchant thuộc center — VNPAY ký bằng khoá của họ.
     * Dùng nhầm khoá hệ thống thì mọi IPN đều "sai chữ ký".</p>
     *
     * <p><b>WHY trả INVALID thay vì FAILED khi chữ ký sai?</b> Chữ ký sai nghĩa là
     * không xác minh được người gửi — có thể là kẻ giả mạo. Đánh FAILED theo lời
     * kẻ giả mạo là để họ huỷ đơn của người khác. INVALID = giữ nguyên trạng thái.</p>
     */
    @Override
    @SuppressWarnings("unchecked")
    public PaymentVerification verifyWebhook(Object rawPayload, Map<String, String> credentials) {
        if (!(rawPayload instanceof Map<?, ?> raw) || raw.isEmpty()) {
            return PaymentVerification.invalid("VNPAY IPN: payload rỗng hoặc sai định dạng");
        }
        Map<String, String> params = new LinkedHashMap<>();
        raw.forEach((k, v) -> {
            if (k != null && v != null) params.put(String.valueOf(k), String.valueOf(v));
        });

        Creds creds;
        try {
            creds = readCredentials(credentials);
        } catch (BusinessException ex) {
            return PaymentVerification.invalid(ex.getMessage());
        }

        String orderCode = params.get("vnp_TxnRef");
        String secureHash = params.get("vnp_SecureHash");
        String responseCode = params.get("vnp_ResponseCode");
        String txnStatus = params.get("vnp_TransactionStatus");
        String txnNo = params.get("vnp_TransactionNo");

        if (orderCode == null || secureHash == null || responseCode == null) {
            return PaymentVerification.invalid("VNPAY IPN: thiếu tham số bắt buộc");
        }
        if (!VnPayLibrary.validateSignature(params, secureHash, creds.hashSecret())) {
            log.warn("VNPAY tuition IPN SAI CHỮ KÝ: orderCode={}", orderCode);
            return PaymentVerification.invalid("Chữ ký VNPAY không hợp lệ");
        }

        Long paidAmount = parseAmount(params.get("vnp_Amount"));
        if (paidAmount == null && params.get("vnp_Amount") != null) {
            return PaymentVerification.invalid("VNPAY IPN: vnp_Amount không hợp lệ");
        }

        // Thành công thật khi CẢ vnp_ResponseCode LẪN vnp_TransactionStatus = "00"
        // (mirror VnPayGateway) — chỉ xét 1 trong 2 sẽ lọt case đã authorize nhưng
        // capture hỏng.
        if ("00".equals(responseCode) && "00".equals(txnStatus)) {
            return PaymentVerification.success(orderCode, txnNo,
                    paidAmount != null ? paidAmount : 0L, responseCode);
        }
        if ("24".equals(responseCode)) {
            return PaymentVerification.cancelled(orderCode, responseCode);
        }
        return PaymentVerification.failed(orderCode, responseCode,
                "VNPAY từ chối giao dịch, mã: " + responseCode);
    }

    /**
     * Đưa {@code vnp_Amount} (VND × 100) về VND.
     *
     * <p>Làm tròn LÊN thay vì chia nguyên — nguyên văn lý do ở
     * {@link VnPayGateway#verifyCallback}: giao dịch hợp lệ luôn chia hết 100, còn
     * số tiền bị can thiệp ở 2 chữ số cuối mà chia nguyên sẽ NUỐT phần lẻ và khớp
     * đúng số tiền đơn hàng → lọt kiểm tra số tiền.</p>
     */
    private Long parseAmount(String amountStr) {
        if (amountStr == null) return null;
        try {
            return Math.floorDiv(Long.parseLong(amountStr) + 99L, 100L);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // ĐỐI SOÁT CHỦ ĐỘNG
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * <b>CHƯA hỗ trợ — và đây là giới hạn của VNPAY, không phải việc bỏ dở.</b>
     *
     * <p>Lệnh {@code querydr} bắt buộc có {@code vnp_TransactionDate} (thời điểm tạo
     * giao dịch gốc) để dựng chuỗi ký; xem {@code VnPayGateway.queryTransaction},
     * nơi tham số đó được truyền vào từ {@code invoice.createdAt}. Interface
     * {@link TuitionPaymentGateway#queryPaymentLink} chỉ đưa {@code orderCode} —
     * PayOS tra cứu được chỉ bằng mã đơn nên hợp đồng interface được thiết kế theo
     * PayOS.</p>
     *
     * <p>Trả INVALID (không đổi trạng thái đơn) là hành vi đúng: thà không đối soát
     * được còn hơn đánh dấu sai một đơn phụ huynh đang trả dở. Muốn hỗ trợ thật thì
     * phải mở rộng interface để truyền thêm ngày tạo đơn — đụng cả PayOS, nên để
     * lại cho khi thực sự cần.</p>
     */
    @Override
    public PaymentVerification queryPaymentLink(String orderCode, Map<String, String> credentials) {
        log.warn("VNPAY tuition: chưa hỗ trợ đối soát chủ động (thiếu vnp_TransactionDate), orderCode={}", orderCode);
        return PaymentVerification.invalid(
                "VNPAY chưa hỗ trợ đối soát chủ động cho học phí — chờ IPN hoặc đối chiếu tay trên cổng VNPAY.");
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private record Creds(String tmnCode, String hashSecret) {}

    private Creds readCredentials(Map<String, String> credentials) {
        String tmnCode = credentials == null ? null : credentials.get(KEY_TMN_CODE);
        String hashSecret = credentials == null ? null : credentials.get(KEY_HASH_SECRET);
        if (isBlank(tmnCode) || isBlank(hashSecret)) {
            throw new BusinessException("Thiếu cấu hình VNPAY của trung tâm (tmnCode/hashSecret).");
        }
        return new Creds(tmnCode, hashSecret);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * WHY chỉ giữ ASCII và bỏ dấu câu lạ?
     * -> {@code vnp_OrderInfo} tham gia vào chuỗi ký. Ký tự non-ASCII (đặc biệt
     *    em-dash U+2014) bị JVM và VNPAY encode khác nhau → "Sai chữ ký" từ cổng.
     *    Đây là lỗi đã từng xảy ra ở luồng subscription, không lặp lại.
     */
    private String safeOrderInfo(String description) {
        String base = (description == null || description.isBlank()) ? "Hoc phi" : description;
        String ascii = base.replaceAll("[^A-Za-z0-9 ]", " ").trim();
        if (ascii.isBlank()) ascii = "Hoc phi";
        return ascii.length() > 100 ? ascii.substring(0, 100) : ascii;
    }

    /** Credential keys dùng chung với resolver/service khi build map từ JSON. */
    public static final class CredentialKeys {
        public static final String TMN_CODE = KEY_TMN_CODE;
        public static final String HASH_SECRET = KEY_HASH_SECRET;
        private CredentialKeys() {}
    }
}
