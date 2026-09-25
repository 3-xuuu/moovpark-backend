package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import com.fasterxml.jackson.databind.JsonNode;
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

    /**
     * Endpoint Merchant Web API (lệnh {@code querydr}) — cũng là địa chỉ của VNPAY,
     * không phải thông tin của center, nên dùng chung config toàn hệ thống.
     */
    @Value("${app.vnpay.api-url:}")
    private String apiUrl;

    /**
     * RestClient riêng có timeout rõ ràng, dựng 1 lần lúc khởi động.
     *
     * <p>WHY phải đặt timeout? Đối soát là tác vụ nền chạy theo lịch; nếu API VNPAY
     * treo mà không có timeout thì thread bị giữ vô hạn và cả batch đứng.</p>
     */
    private RestClient apiClient;

    @PostConstruct
    void initApiClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.apiClient = RestClient.builder().requestFactory(factory).build();
    }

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

        if (!supportsCurrency(request.currency())) {
            throw new BusinessException("The center's VNPAY merchant can only collect VND.");
        }
        long vndAmount = toVendorAmount(request.amount(), request.currency());
        if (vndAmount <= 0) {
            throw new BusinessException("Amount must be > 0");
        }
        if (request.orderCode() == null) {
            throw new BusinessException("Order code is missing (orderCode)");
        }

        LocalDateTime now = LocalDateTime.now(VN_ZONE);

        Map<String, String> params = new HashMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", creds.tmnCode());
        // VND × 100 — khác PayOS (VND nguyên). Xem javadoc class.
        params.put("vnp_Amount", String.valueOf(vndAmount * 100L));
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
                request.orderCode(), vndAmount, creds.tmnCode());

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
     * Đối soát chủ động bằng lệnh {@code querydr} của Merchant Web API.
     *
     * <p><b>Vì sao cần dù đã có IPN?</b> IPN không đảm bảo tới 100% (mạng lỗi, server
     * restart đúng lúc). Phụ huynh trả tiền mà IPN rớt thì đơn treo PENDING vĩnh
     * viễn — tiền đã thu nhưng học phí không được ghi nhận.</p>
     *
     * <p><b>Khác {@code VnPayGateway.queryTransaction} ở đúng một chỗ:</b> tmnCode và
     * hashSecret lấy từ credential CỦA CENTER truyền vào, không phải config hệ thống.
     * Ký bằng khoá của MoovPark thì VNPAY trả "sai chữ ký" cho mọi truy vấn.</p>
     *
     * <p><b>Mọi lỗi đều trả INVALID, không bao giờ FAILED.</b> INVALID nghĩa là "chưa
     * xác định được" và giữ nguyên trạng thái đơn; đánh FAILED vì lỗi mạng sẽ khoá
     * cứng một đơn mà phụ huynh có thể vẫn đang trả dở.</p>
     */
    @Override
    public PaymentVerification queryPaymentLink(String orderCode, String paymentLinkId,
                                                 LocalDateTime createdAt,
                                                 Map<String, String> credentials) {
        final Creds creds;
        try {
            creds = readCredentials(credentials);
        } catch (BusinessException ex) {
            return PaymentVerification.invalid(ex.getMessage());
        }
        if (apiUrl == null || apiUrl.isBlank()) {
            return PaymentVerification.invalid("Chưa cấu hình app.vnpay.api-url — không đối soát được.");
        }

        String requestId = UUID.randomUUID().toString().replace("-", "");
        String createDate = LocalDateTime.now(VN_ZONE).format(DATE_FMT);
        // vnp_TransactionDate PHẢI khớp giờ VN đã gửi lúc createCheckout (hàm đó
        // hardcode VN_ZONE). createdAt lưu theo wall-clock của hệ thống; server chạy
        // UTC nên nếu dùng thẳng sẽ lệch 7 giờ → VNPAY báo "không tìm thấy giao dịch".
        String txnDate = (createdAt != null)
                ? createdAt.atZone(ZoneId.systemDefault())
                        .withZoneSameInstant(VN_ZONE).toLocalDateTime().format(DATE_FMT)
                : LocalDateTime.now(VN_ZONE).format(DATE_FMT);
        String orderInfo = "Query transaction " + orderCode;

        // Thứ tự field của chuỗi ký querydr là pipe-join, KHÔNG url-encode — khác hẳn
        // luồng pay. Sai thứ tự = sai chữ ký, không có thông báo nào rõ hơn thế.
        String hashData = String.join("|",
                requestId, "2.1.0", "querydr", creds.tmnCode(), orderCode,
                txnDate, createDate, FALLBACK_IP, orderInfo);
        String secureHash = VnPayLibrary.hmacSHA512(creds.hashSecret(), hashData);

        Map<String, String> body = new LinkedHashMap<>();
        body.put("vnp_RequestId", requestId);
        body.put("vnp_Version", "2.1.0");
        body.put("vnp_Command", "querydr");
        body.put("vnp_TmnCode", creds.tmnCode());
        body.put("vnp_TxnRef", orderCode);
        body.put("vnp_OrderInfo", orderInfo);
        body.put("vnp_TransactionDate", txnDate);
        body.put("vnp_CreateDate", createDate);
        body.put("vnp_IpAddr", FALLBACK_IP);
        body.put("vnp_SecureHash", secureHash);

        try {
            JsonNode res = apiClient.post()
                    .uri(apiUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (res == null) return PaymentVerification.invalid("querydr: response rỗng");
            return parseQueryResponse(orderCode, res, creds.hashSecret());
        } catch (Exception ex) {
            log.error("VNPAY tuition querydr lỗi: orderCode={}", orderCode, ex);
            return PaymentVerification.invalid("querydr lỗi: " + ex.getMessage());
        }
    }

    /**
     * Tách khỏi {@link #queryPaymentLink} để test được phần phân nhánh mà không cần
     * gọi API thật — mirror {@code PayOsGateway.mapPaymentLinkStatus}.
     *
     * <p>{@code vnp_ResponseCode} là kết quả của LỆNH TRUY VẤN (00 = truy vấn OK,
     * 91 = không thấy giao dịch). {@code vnp_TransactionStatus} mới là kết cục THẬT
     * của giao dịch. Lẫn hai cái này là báo thành công cho một đơn chưa ai trả.</p>
     */
    PaymentVerification parseQueryResponse(String orderCode, JsonNode res, String hashSecret) {
        String responseCode = text(res, "vnp_ResponseCode");
        String txnStatus = text(res, "vnp_TransactionStatus");
        String txnNo = text(res, "vnp_TransactionNo");
        String message = text(res, "vnp_Message");

        if (!verifyQuerySignature(res, hashSecret)) {
            // Không có toggle strict như luồng subscription: đây là tiền của center,
            // không đối soát được thì để nguyên còn hơn tin một response chưa xác thực.
            log.warn("VNPAY tuition querydr SAI CHỮ KÝ response: orderCode={}", orderCode);
            return PaymentVerification.invalid("querydr: chữ ký response không hợp lệ");
        }
        if (!"00".equals(responseCode)) {
            return PaymentVerification.invalid("querydr responseCode=" + responseCode + ": " + message);
        }

        Long paidAmount = parseAmount(text(res, "vnp_Amount"));
        if ("00".equals(txnStatus)) {
            return PaymentVerification.success(orderCode, txnNo, paidAmount != null ? paidAmount : 0L, txnStatus);
        }
        if ("24".equals(txnStatus)) {
            return PaymentVerification.cancelled(orderCode, txnStatus);
        }
        return PaymentVerification.failed(orderCode, txnStatus, "querydr txnStatus=" + txnStatus);
    }

    /** Thứ tự field theo spec 2.1.0. Field promo optional nên build bằng chuỗi rỗng khi thiếu. */
    private boolean verifyQuerySignature(JsonNode res, String hashSecret) {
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
        return VnPayLibrary.hmacSHA512(hashSecret, hashData).equalsIgnoreCase(received);
    }

    private String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v == null || v.isNull()) ? null : v.asText();
    }

    private String nz(String s) { return s == null ? "" : s; }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private record Creds(String tmnCode, String hashSecret) {}

    private Creds readCredentials(Map<String, String> credentials) {
        String tmnCode = credentials == null ? null : credentials.get(KEY_TMN_CODE);
        String hashSecret = credentials == null ? null : credentials.get(KEY_HASH_SECRET);
        if (isBlank(tmnCode) || isBlank(hashSecret)) {
            throw new BusinessException("The center's VNPAY configuration is missing (tmnCode/hashSecret).");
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
