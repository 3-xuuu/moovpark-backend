package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import vn.payos.PayOS;
import vn.payos.exception.APIException;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLink;
import vn.payos.model.webhooks.WebhookData;

import java.util.Map;

/**
 * PayOsGateway — implementation dùng SDK CHÍNH THỨC {@code vn.payos:payos-java}
 * (KHÔNG tự viết HMAC-SHA256 — signature cho cả create-checkout lẫn verify
 * webhook đều do SDK tự tính, xem RequestOptions.SignatureOptions nội bộ SDK
 * và {@code PayOS.webhooks().verify(...)}). Đã xác minh trực tiếp bytecode +
 * sources jar + repo demo chính chủ payOSHQ/payos-demo-java-spring
 * (2026-08-16), KHÔNG suy đoán từ docs prose (từng bị sai 1 lần với VietQR
 * Session.list, lần này đi thẳng SDK gốc).
 *
 * WHY new PayOS(...) MỖI LẦN GỌI thay vì 1 instance @Component singleton?
 * -> Credential PER-TENANT (mỗi center 1 bộ client-id/api-key/checksum-key),
 *    KHÔNG có khái niệm "1 bộ config toàn cục" như VNPAY/Stripe. PayOS client
 *    nhẹ (constructor thuần, không I/O), tạo mới theo credentials truyền vào
 *    an toàn hơn hẳn field static/global (chính là vấn đề StripeGateway đang
 *    có — Stripe.apiKey static — mà thiết kế per-tenant này PHẢI tránh).
 */
@Component
@Slf4j
public class PayOsGateway implements TuitionPaymentGateway {

    /** WebhookData.code của PayOS khi thanh toán thành công. */
    private static final String PAYOS_SUCCESS_CODE = "00";
    private static final String KEY_CLIENT_ID = "clientId";
    private static final String KEY_API_KEY = "apiKey";
    private static final String KEY_CHECKSUM_KEY = "checksumKey";

    /**
     * PayOS can default to a longer link lifetime; pin it below the hold grace so a late webhook
     * always finds the reservation still ACTIVE (P1-1).
     */
    @Value("${app.tuition-payment.vendor-link-ttl-minutes:60}")
    private int vendorLinkTtlMinutes = 60;

    @Override
    public TuitionPaymentProvider provider() {
        return TuitionPaymentProvider.PAYOS;
    }

    @Override
    public TuitionCheckoutResult createCheckout(TuitionCheckoutRequest request, Map<String, String> credentials) {
        PayOS client = buildClient(credentials);

        if (!supportsCurrency(request.currency())) {
            throw new BusinessException("The center's PayOS account can only collect VND.");
        }

        CreatePaymentLinkRequest req = CreatePaymentLinkRequest.builder()
                .orderCode(request.orderCode())
                .amount(toVendorAmount(request.amount(), request.currency()))
                .description(safeDescription(request.description()))
                .returnUrl(request.returnUrl())
                .cancelUrl(request.cancelUrl())
                // PayOS expects Unix seconds. Keep the link shorter than the hold grace (P1-1).
                .expiredAt(java.time.Instant.now().plusSeconds(vendorLinkTtlMinutes * 60L).getEpochSecond())
                .build();

        try {
            CreatePaymentLinkResponse resp = client.paymentRequests().create(req);
            log.info("PayOS checkout created: orderCode={}, paymentLinkId={}, amount={}",
                    resp.getOrderCode(), resp.getPaymentLinkId(), resp.getAmount());
            return new TuitionCheckoutResult(resp.getCheckoutUrl(), resp.getQrCode(), resp.getOrderCode(),
                    resp.getPaymentLinkId());
        } catch (Exception ex) {
            // WHY catch Exception (không chỉ PayOSException)?
            // -> SDK model dùng Lombok @NonNull trên field bắt buộc (vd
            //    WebhookData.amount) — response thiếu field đó ném thẳng
            //    NullPointerException từ TẦNG DESERIALIZE, KHÔNG phải
            //    PayOSException (đã xác minh qua javap: setAmount(null) ném
            //    NPE trực tiếp). Chỉ bắt PayOSException sẽ để lọt NPE này ra
            //    ngoài thành lỗi 500 thô thay vì thông báo rõ ràng.
            log.error("PayOS createCheckout failed: orderCode={}, payosCode={}",
                    request.orderCode(), payosErrorCode(ex), ex);
            throw toCheckoutFailure(ex);
        }
    }

    /**
     * Lỗi tạo link → {@link BusinessException} trả về client. Tách riêng để test không cần
     * gọi PayOS thật (cùng lý do mapWebhookData/mapPaymentLinkStatus).
     *
     * WHY KHÔNG nối ex.getMessage() vào message như trước?
     * -> Với lỗi từ API, message của SDK chính là {@code desc} server PayOS trả về, và desc
     *    đó TIẾNG VIỆT (vd "Cổng thanh toán không tồn tại hoặc đã tạm dừng, vui lòng chọn
     *    cổng khác.") — từng hiện nguyên văn trên app phụ huynh ở mọi ngôn ngữ. Client nhận
     *    {@link TuitionPaymentGateway#ERROR_GATEWAY_UNAVAILABLE} để tự dịch; message tiếng Anh
     *    chỉ kèm MÃ lỗi PayOS cho staff tra cứu; desc gốc nằm trong log của createCheckout.
     */
    static BusinessException toCheckoutFailure(Exception ex) {
        String payosCode = payosErrorCode(ex);
        return new BusinessException(ERROR_GATEWAY_UNAVAILABLE,
                "Could not create the PayOS payment link"
                        + (payosCode != null ? " (PayOS error code " + payosCode + ")." : "."));
    }

    /** Mã lỗi PayOS nếu là lỗi từ API; null khi lỗi mạng/timeout/NPE lúc deserialize. */
    private static String payosErrorCode(Exception ex) {
        return ex instanceof APIException api ? api.getErrorCode().orElse(null) : null;
    }

    /** Huỷ link qua {@code paymentRequests().cancel(orderCode)}; link đã trả / đã huỷ thì PayOS từ chối — bỏ qua. */
    @Override
    public void cancelCheckout(String orderCode, String paymentLinkId, Map<String, String> credentials) {
        long code;
        try {
            code = Long.parseLong(orderCode);
        } catch (NumberFormatException ex) {
            return;
        }
        buildClient(credentials).paymentRequests().cancel(code, "Cancelled by the school");
        log.info("PayOS payment link cancelled: orderCode={}", orderCode);
    }

    /**
     * WHY nhận Object thay vì String/Map cụ thể?
     * -> Mirror đúng chữ ký {@code PayOS.webhooks().verify(Object)} của SDK
     *    (xem payos-demo-java-spring/PaymentController: {@code @RequestBody
     *    Object body} rồi truyền thẳng — Spring tự deserialize JSON thành
     *    LinkedHashMap, SDK tự biết cách xử lý). Ép kiểu String/Map ở tầng
     *    interface sẽ phải tự parse lại JSON, thừa 1 bước rồi lại đưa về
     *    Object cho SDK — vô nghĩa.
     */
    @Override
    public PaymentVerification verifyWebhook(Object rawPayload, Map<String, String> credentials) {
        PayOS client = buildClient(credentials);
        try {
            WebhookData data = client.webhooks().verify(rawPayload);
            return mapWebhookData(data);
        } catch (Exception ex) {
            // Bắt Exception rộng (không chỉ PayOSException) — cùng lý do
            // createCheckout: field @NonNull thiếu trong payload ném thẳng
            // NullPointerException, không đi qua PayOSException. Webhook PHẢI
            // trả 200 cho vendor (idempotent — không bị retry vô ích), giữ
            // nguyên trạng thái invoice khi chưa xác định được, KHÔNG throw.
            log.warn("PayOS webhook verify failed: {}", ex.getMessage());
            return PaymentVerification.invalid("PayOS webhook verify failed: " + ex.getMessage());
        }
    }

    /**
     * Map WebhookData ĐÃ VERIFY chữ ký → PaymentVerification. Tách khỏi
     * verifyWebhook (thay vì inline) để test được logic map mà KHÔNG cần gọi
     * PayOS API thật — mirror StripeGateway.resolveOutcome.
     *
     * WHY chỉ code "00" mới là SUCCESS?
     * -> Chữ ký hợp lệ chỉ chứng minh payload do PayOS gửi, KHÔNG chứng minh giao dịch
     *    thành công: {@code data.code} mới là kết quả ("00" = thanh toán thành công, theo
     *    tài liệu PayOS). Trước đây mọi webhook ký đúng đều bị coi là đã thanh toán, nên
     *    một thông báo thất bại/huỷ có chữ ký hợp lệ vẫn đánh dấu hoá đơn PAID (TC-M-08).
     *    Code khác "00" → unresolved (INVALID kèm orderId): giữ nguyên trạng thái, để
     *    đối soát chủ động qua queryPaymentLink quyết định (cùng cách xử lý khi chưa xác định).
     *
     * WHY KHÔNG null-check data.getAmount()/getCode()?
     * -> Đã xác minh qua javap: WebhookData.amount và code là Lombok @NonNull — cả
     *    setter lẫn builder ném NullPointerException nếu null, KHÔNG BAO GIỜ
     *    tới được đây với giá trị null (chặn từ tầng deserialize của SDK).
     */
    PaymentVerification mapWebhookData(WebhookData data) {
        if (!PAYOS_SUCCESS_CODE.equals(data.getCode())) {
            return PaymentVerification.unresolved(String.valueOf(data.getOrderCode()), data.getCode(),
                    "PayOS webhook reports code " + data.getCode() + ", not a successful payment");
        }
        return PaymentVerification.success(
                String.valueOf(data.getOrderCode()),
                data.getReference(),
                data.getAmount(),
                data.getCode());
    }

    /**
     * Đối soát chủ động qua {@code paymentRequests().get(orderCode)} — dùng khi
     * webhook miss. status PENDING/UNDERPAID/PROCESSING = chưa xác định, trả
     * INVALID (giữ nguyên) — CHỈ PAID mới coi là SUCCESS thật.
     */
    @Override
    public PaymentVerification queryPaymentLink(String orderCode, String paymentLinkId,
                                                 java.time.LocalDateTime createdAt,
                                                 Map<String, String> credentials) {
        // createdAt và paymentLinkId không dùng: PayOS tra cứu chỉ bằng orderCode. Hai
        // tham số tồn tại vì VNPAY cần createdAt và Stripe cần paymentLinkId (xem javadoc
        // interface) — bỏ qua ở đây là đúng, không phải sót.
        PayOS client = buildClient(credentials);
        long code;
        try {
            code = Long.parseLong(orderCode);
        } catch (NumberFormatException ex) {
            return PaymentVerification.invalid("orderCode không hợp lệ: " + orderCode);
        }

        try {
            PaymentLink link = client.paymentRequests().get(code);
            return mapPaymentLinkStatus(orderCode, link);
        } catch (Exception ex) {
            // Exception rộng — cùng lý do verifyWebhook (field @NonNull thiếu
            // ném NPE, không phải PayOSException). Lỗi mạng/timeout/parse ở
            // đây KHÔNG được đổi trạng thái invoice — để lần reconcile sau xử lý.
            log.error("PayOS queryPaymentLink failed: orderCode={}", orderCode, ex);
            return PaymentVerification.invalid("PayOS query error: " + ex.getMessage());
        }
    }

    /** Tách khỏi queryPaymentLink để test bằng PaymentLink dựng qua builder — không cần API thật. */
    PaymentVerification mapPaymentLinkStatus(String orderCode, PaymentLink link) {
        return switch (link.getStatus()) {
            case PAID -> PaymentVerification.success(orderCode, null,
                    link.getAmountPaid() != null ? link.getAmountPaid() : 0L, "PAID");
            case CANCELLED -> PaymentVerification.cancelled(orderCode, "CANCELLED");
            case EXPIRED, FAILED -> PaymentVerification.failed(orderCode, link.getStatus().name(),
                    "PayOS payment link status=" + link.getStatus());
            // PENDING/UNDERPAID/PROCESSING: chưa xác định kết cục, KHÔNG được
            // đánh FAILED oan — user có thể đang trả dở (giống bug đã fix ở Stripe).
            default -> PaymentVerification.invalid("PayOS payment link chưa xác định: " + link.getStatus());
        };
    }

    private PayOS buildClient(Map<String, String> credentials) {
        String clientId = credentials.get(KEY_CLIENT_ID);
        String apiKey = credentials.get(KEY_API_KEY);
        String checksumKey = credentials.get(KEY_CHECKSUM_KEY);
        if (isBlank(clientId) || isBlank(apiKey) || isBlank(checksumKey)) {
            throw new BusinessException("PayOS configuration is missing (clientId/apiKey/checksumKey).");
        }
        return new PayOS(clientId, apiKey, checksumKey);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /**
     * WHY cắt còn 9 ký tự?
     * -> Xác minh trực tiếp docs PayOS (api/#tag/payment-request, 2026-08-16):
     *    "Mô tả thanh toán, với tài khoản ngân hàng không phải liên kết qua
     *    payOS thì giới hạn ký tự là 9". Không biết trước STK center có
     *    "liên kết qua PayOS" hay không (phụ thuộc cách họ tự setup tài
     *    khoản) — dùng giới hạn CHẶT hơn (9) để an toàn cho cả 2 trường hợp,
     *    tránh API reject vì description dài quá ở case phổ biến hơn.
     */
    private static final int DESCRIPTION_MAX_LEN = 9;

    private String safeDescription(String desc) {
        if (desc == null || desc.isBlank()) return "Hoc phi";
        return desc.length() > DESCRIPTION_MAX_LEN ? desc.substring(0, DESCRIPTION_MAX_LEN) : desc;
    }

    /** Credential keys chuẩn dùng chung với TuitionPaymentGatewayResolver khi build map từ JSON. */
    public static final class CredentialKeys {
        public static final String CLIENT_ID = KEY_CLIENT_ID;
        public static final String API_KEY = KEY_API_KEY;
        public static final String CHECKSUM_KEY = KEY_CHECKSUM_KEY;
        private CredentialKeys() {}
    }
}
