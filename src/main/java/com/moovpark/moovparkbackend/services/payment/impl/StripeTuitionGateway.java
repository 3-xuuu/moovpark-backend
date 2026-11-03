package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.services.payment.dto.StripeWebhookPayload;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

/**
 * StripeTuitionGateway — cổng thu học phí cho CENTER QUỐC TẾ, dùng Secret Key
 * RIÊNG của từng center (mô hình "direct API key", KHÔNG phải Stripe Connect —
 * tiền về thẳng tài khoản Stripe của center, MoovPark không đứng giữa và không
 * thu application fee).
 *
 * <p><b>WHY tách hẳn khỏi {@link StripeGateway}?</b> {@code StripeGateway} là
 * merchant CỦA MOOVPARK thu subscription: 1 secret key toàn hệ thống, nạp qua
 * {@code @Value} rồi gán vào {@code Stripe.apiKey} — một field STATIC GLOBAL.
 * Ở đây credential là per-tenant, nên chạm vào field static đó là mở đúng lỗ
 * hổng nguy hiểm nhất của thiết kế này: hai request của hai center chạy song
 * song sẽ ghi đè key của nhau và center A tạo được đơn thu tiền về tài khoản
 * center B. Vì vậy MỌI lời gọi ở class này đều truyền {@link RequestOptions}
 * mang key riêng, và class TUYỆT ĐỐI không được đụng {@code Stripe.apiKey}
 * (cùng lý do PayOsGateway tạo client mới mỗi lần gọi — xem javadoc class đó).</p>
 */
@Component
@Slf4j
public class StripeTuitionGateway implements TuitionPaymentGateway {

    private static final String KEY_SECRET_KEY = "secretKey";
    private static final String KEY_WEBHOOK_SECRET = "webhookSecret";
    private static final String KEY_PUBLISHABLE_KEY = "publishableKey";

    /** Stripe defaults to 24h; pin it below the hold grace so a late webhook still finds the hold (P1-1). */
    @Value("${app.tuition-payment.vendor-link-ttl-minutes:60}")
    private int vendorLinkTtlMinutes = 60;

    /** Metadata key mang mã đơn phía ta — trùng quy ước đã dùng ở StripeGateway (subscription). */
    private static final String META_ORDER_CODE = "orderCode";

    /**
     * Currency KHÔNG có đơn vị lẻ theo ĐỊNH NGHĨA CỦA STRIPE (docs "Zero-decimal
     * currencies", đối chiếu 2026-09-07).
     *
     * <p><b>GOTCHA — KHÁC bảng nội bộ {@code CurrencyResolver.minorUnitsPerMajor}:</b>
     * bảng đó xếp IDR và ISK vào nhóm 0 chữ số thập phân (đúng cho lương/hoa hồng
     * theo tập quán địa phương), nhưng Stripe tính IDR và ISK theo 2 chữ số thập
     * phân. Dùng nhầm bảng = số tiền gửi lên Stripe sai đúng 100 lần, API vẫn nhận,
     * không lỗi, không log. Đây là lý do {@code toVendorAmount} thuộc về gateway
     * chứ không phải một util dùng chung.</p>
     */
    private static final Set<String> ZERO_DECIMAL = Set.of(
            "BIF", "CLP", "DJF", "GNF", "JPY", "KMF", "KRW", "MGA",
            "PYG", "RWF", "UGX", "VND", "VUV", "XAF", "XOF", "XPF");

    /**
     * Currency Stripe tính theo 3 chữ số thập phân, và bắt buộc số tiền phải là
     * bội của 10 đơn vị nhỏ nhất.
     */
    private static final Set<String> THREE_DECIMAL = Set.of("BHD", "JOD", "KWD", "OMR", "TND");

    @Override
    public TuitionPaymentProvider provider() {
        return TuitionPaymentProvider.STRIPE;
    }

    /**
     * Stripe thu được hầu hết đồng tiền — ở đây chỉ kiểm tra hình thức mã ISO.
     * Danh sách hợp lệ THẬT SỰ còn phụ thuộc quốc gia tài khoản Stripe của center;
     * sai thì Stripe từ chối ngay lúc createCheckout với thông báo rõ ràng, chứ
     * không âm thầm thu sai — nên siết thêm ở đây chỉ tạo cảm giác an toàn giả.
     */
    @Override
    public boolean supportsCurrency(String currencyCode) {
        return currencyCode != null && currencyCode.trim().length() == 3;
    }

    /** Quy đổi sang đơn vị nhỏ nhất theo ĐÚNG bảng của Stripe (xem {@link #ZERO_DECIMAL}). */
    @Override
    public long toVendorAmount(BigDecimal amount, String currencyCode) {
        if (amount == null) {
            throw new BusinessException("Payment amount is missing.");
        }
        String cur = normalizeCurrency(currencyCode);
        int scale = ZERO_DECIMAL.contains(cur) ? 0 : THREE_DECIMAL.contains(cur) ? 3 : 2;
        long minor;
        try {
            minor = amount.setScale(scale).movePointRight(scale).longValueExact();
        } catch (ArithmeticException ex) {
            throw new BusinessException("Amount " + amount.toPlainString() + " " + cur
                    + " exceeds the number of decimal places allowed for this currency (" + scale + ").");
        }
        // Stripe yêu cầu currency 3 chữ số thập phân phải chia hết cho 10 đơn vị nhỏ
        // nhất. Tự làm tròn ở đây sẽ lệch với số tiền in trên phiếu thu -> chặn thẳng.
        if (scale == 3 && minor % 10 != 0) {
            throw new BusinessException("Stripe requires the amount in " + cur
                    + " to be divisible by 0.010 — current amount: " + amount.toPlainString());
        }
        return minor;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CREATE CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Tạo Checkout Session (mode=PAYMENT, one-time) trên tài khoản Stripe của center.
     *
     * <p><b>WHY {@code client_reference_id} = orderCode VÀ metadata cũng mang orderCode?</b>
     * Webhook đọc {@code client_reference_id} là đường chính, nhưng trường này nullable
     * ở một vài luồng của Stripe. Metadata là dây an toàn thứ hai — mirror đúng cách
     * {@code StripeGateway} (subscription) đã làm.</p>
     *
     * <p><b>WHY KHÔNG chèn {@code {CHECKOUT_SESSION_ID}} vào returnUrl như luồng
     * subscription?</b> Luồng subscription bắt FE đọc session id trên URL rồi POST
     * ngược lên BE để verify. Luồng học phí KHÔNG cần: nguồn chân lý là webhook đã ký
     * cộng job đối soát {@code TuitionReconciliationJob}, còn returnUrl chỉ là trang
     * thông báo cho phụ huynh. Thêm placeholder ở đây sẽ tạo cảm giác sai rằng FE
     * được phép tự xác nhận đã thu tiền.</p>
     */
    @Override
    public TuitionCheckoutResult createCheckout(TuitionCheckoutRequest request, Map<String, String> credentials) {
        RequestOptions options = buildOptions(credentials);
        String currency = normalizeCurrency(request.currency());
        long unitAmount = toVendorAmount(request.amount(), currency);
        if (unitAmount <= 0) {
            throw new BusinessException("Amount must be greater than 0.");
        }

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(request.returnUrl())
                .setCancelUrl(request.cancelUrl())
                .setClientReferenceId(String.valueOf(request.orderCode()))
                // Stripe expects Unix seconds; keep the session shorter than the hold grace (P1-1).
                .setExpiresAt(java.time.Instant.now().plusSeconds(vendorLinkTtlMinutes * 60L).getEpochSecond())
                .putMetadata(META_ORDER_CODE, String.valueOf(request.orderCode()))
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(currency.toLowerCase())
                                .setUnitAmount(unitAmount)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(safeProductName(request.description()))
                                        .build())
                                .build())
                        .build())
                // Metadata phải nằm CẢ trên PaymentIntent: nhiều màn đối soát phía Stripe
                // chỉ hiện PaymentIntent chứ không kèm Session.
                .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder()
                        .putMetadata(META_ORDER_CODE, String.valueOf(request.orderCode()))
                        .build());

        if (request.customerEmail() != null && !request.customerEmail().isBlank()) {
            builder.setCustomerEmail(request.customerEmail().trim());
        }

        try {
            Session session = Session.create(builder.build(), options);
            log.info("Stripe tuition checkout created: orderCode={}, sessionId={}, amount={} {}",
                    request.orderCode(), session.getId(), unitAmount, currency);
            // qrCode = null: Stripe không phát chuỗi QR EMV như PayOS — phụ huynh luôn
            // đi qua trang checkout Stripe-hosted.
            return new TuitionCheckoutResult(session.getUrl(), null, request.orderCode(), session.getId());
        } catch (Exception ex) {
            log.error("Stripe tuition createCheckout failed: orderCode={}", request.orderCode(), ex);
            // Không nối ex.getMessage() cho client — cùng lý do PayOsGateway.toCheckoutFailure:
            // lời vendor không dành cho phụ huynh (lỗi xác thực của Stripe còn kèm gợi ý key đã
            // che). Chi tiết đã nằm trong log ngay trên; client nhận errorCode để tự dịch.
            String stripeCode = ex instanceof StripeException se ? se.getCode() : null;
            throw new BusinessException(ERROR_GATEWAY_UNAVAILABLE,
                    "Could not create the Stripe payment link"
                            + (stripeCode != null ? " (Stripe error code " + stripeCode + ")." : "."));
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // WEBHOOK
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * @param rawPayload BẮT BUỘC là {@link StripeWebhookPayload} — xem javadoc record đó
     *                   (chữ ký ký trên chuỗi byte gốc; parse rồi serialize lại là hỏng).
     */
    @Override
    public PaymentVerification verifyWebhook(Object rawPayload, Map<String, String> credentials) {
        if (!(rawPayload instanceof StripeWebhookPayload payload)) {
            return PaymentVerification.invalid(
                    "Stripe webhook cần StripeWebhookPayload (body thô + chữ ký), nhận được: "
                            + (rawPayload == null ? "null" : rawPayload.getClass().getSimpleName()));
        }
        String webhookSecret = credentials.get(KEY_WEBHOOK_SECRET);
        if (isBlank(webhookSecret)) {
            return PaymentVerification.invalid("Trung tâm chưa lưu Webhook Signing Secret của Stripe.");
        }

        Event event;
        try {
            event = Webhook.constructEvent(payload.rawBody(), payload.signatureHeader(), webhookSecret);
        } catch (SignatureVerificationException ex) {
            log.warn("Stripe webhook chữ ký sai: {}", ex.getMessage());
            return PaymentVerification.invalid("Stripe webhook signature không hợp lệ.");
        } catch (Exception ex) {
            log.warn("Stripe webhook parse lỗi: {}", ex.getMessage());
            return PaymentVerification.invalid("Stripe webhook không đọc được: " + ex.getMessage());
        }
        return mapEvent(event);
    }

    /**
     * Map Event ĐÃ VERIFY chữ ký sang PaymentVerification. Tách khỏi verifyWebhook để
     * test được logic phân nhánh mà KHÔNG cần gọi Stripe thật (mirror
     * {@code PayOsGateway.mapWebhookData} và {@code StripeGateway.resolveOutcome}).
     *
     * <p><b>WHY chỉ nghe 4 event?</b></p>
     * <ul>
     *   <li>{@code checkout.session.completed} — đường chính. NHƯNG chỉ tính là đã thu
     *       tiền khi {@code payment_status = paid}: với phương thức thanh toán chậm
     *       (SEPA debit, Bacs...) session "completed" mà tiền CHƯA về.</li>
     *   <li>{@code checkout.session.async_payment_succeeded} — tiền về sau, đúng cho
     *       nhóm phương thức chậm nói trên. Bỏ event này là mất trắng những đơn đó.</li>
     *   <li>{@code checkout.session.async_payment_failed} và {@code checkout.session.expired}
     *       — kết cục xấu đã chắc chắn, đánh dấu để job đối soát thôi hỏi lại.</li>
     * </ul>
     * <p>Event khác trả INVALID = "không kết luận gì", KHÔNG đổi trạng thái đơn.</p>
     */
    PaymentVerification mapEvent(Event event) {
        String type = event.getType();
        Session session = event.getDataObjectDeserializer().getObject()
                .filter(Session.class::isInstance)
                .map(Session.class::cast)
                .orElse(null);
        if (session == null) {
            // GOTCHA Stripe: getObject() trả empty khi API version của event (đặt trong
            // Dashboard của center) lệch với version SDK đang build. Không có gì để kết
            // luận -> INVALID, và job đối soát sẽ tự hỏi lại bằng Session.retrieve, nên
            // đơn KHÔNG mất tiền, chỉ chậm tối đa một chu kỳ đối soát.
            return PaymentVerification.invalid("Stripe event " + type + " không mang Checkout Session.");
        }
        String orderCode = resolveOrderCode(session);

        return switch (type) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" -> {
                if (!"paid".equals(session.getPaymentStatus())) {
                    // unpaid / no_payment_required: chưa phải tiền thật về tài khoản center.
                    yield PaymentVerification.invalid("Stripe session " + session.getId()
                            + " chưa thu được tiền (payment_status=" + session.getPaymentStatus() + ").");
                }
                yield PaymentVerification.success(orderCode, session.getPaymentIntent(),
                        session.getAmountTotal() != null ? session.getAmountTotal() : 0L, "paid");
            }
            case "checkout.session.expired" -> PaymentVerification.cancelled(orderCode, "expired");
            case "checkout.session.async_payment_failed" -> PaymentVerification.failed(orderCode,
                    "async_payment_failed", "Stripe báo thanh toán thất bại.");
            default -> PaymentVerification.invalid("Stripe event không xử lý: " + type);
        };
    }

    // ──────────────────────────────────────────────────────────────────────────
    // RECONCILE
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Đối soát chủ động bằng {@code Session.retrieve(sessionId)}.
     *
     * <p><b>WHY dùng paymentLinkId chứ không phải orderCode?</b> Stripe KHÔNG cho tra
     * cứu Checkout Session theo {@code client_reference_id} — API list không có filter
     * đó và Search API không hỗ trợ resource {@code checkout.sessions}. Đường duy nhất
     * là id phía Stripe, chính là thứ đã lưu vào {@code TuitionPaymentIntent.paymentLinkId}
     * lúc tạo link.</p>
     */
    @Override
    public PaymentVerification queryPaymentLink(String orderCode, String paymentLinkId,
                                                 LocalDateTime createdAt, Map<String, String> credentials) {
        if (isBlank(paymentLinkId)) {
            // Đơn tạo hỏng giữa chừng (chưa kịp lưu session id) — KHÔNG suy đoán được,
            // giữ nguyên trạng thái thay vì đánh FAILED oan.
            return PaymentVerification.invalid("Đơn Stripe thiếu sessionId — không đối soát được.");
        }
        try {
            Session session = Session.retrieve(paymentLinkId, buildOptions(credentials));
            return mapSessionStatus(orderCode, session);
        } catch (Exception ex) {
            log.error("Stripe queryPaymentLink failed: orderCode={}, sessionId={}", orderCode, paymentLinkId, ex);
            return PaymentVerification.invalid("Stripe query error: " + ex.getMessage());
        }
    }

    /** Cho Checkout Session hết hạn ngay nếu còn mở; session đã trả / đã hết hạn thì giữ nguyên. */
    @Override
    public void cancelCheckout(String orderCode, String paymentLinkId, Map<String, String> credentials) {
        if (isBlank(paymentLinkId)) return;
        try {
            RequestOptions options = buildOptions(credentials);
            Session session = Session.retrieve(paymentLinkId, options);
            if ("open".equals(session.getStatus())) {
                session.expire(options);
                log.info("Stripe checkout session expired: orderCode={}, sessionId={}", orderCode, paymentLinkId);
            }
        } catch (com.stripe.exception.StripeException ex) {
            throw new BusinessException("Could not expire the Stripe checkout session: " + ex.getMessage());
        }
    }

    /** Tách khỏi queryPaymentLink để test bằng Session dựng tay — không cần API thật. */
    PaymentVerification mapSessionStatus(String orderCode, Session session) {
        if ("paid".equals(session.getPaymentStatus())) {
            return PaymentVerification.success(orderCode, session.getPaymentIntent(),
                    session.getAmountTotal() != null ? session.getAmountTotal() : 0L, "paid");
        }
        if ("expired".equals(session.getStatus())) {
            return PaymentVerification.cancelled(orderCode, "expired");
        }
        // status=open (đang trả dở) hoặc payment_status=unpaid: CHƯA xác định kết cục,
        // KHÔNG được đánh FAILED oan — cùng bài học đã fix ở StripeGateway/PayOsGateway.
        return PaymentVerification.invalid("Stripe session chưa xác định: status=" + session.getStatus()
                + ", payment_status=" + session.getPaymentStatus());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * WHY RequestOptions mỗi lần gọi thay vì {@code Stripe.apiKey}?
     * -> Xem javadoc class. Đây là ranh giới an toàn per-tenant, đừng "tối ưu" nó đi.
     */
    private RequestOptions buildOptions(Map<String, String> credentials) {
        String secretKey = credentials.get(KEY_SECRET_KEY);
        if (isBlank(secretKey)) {
            throw new BusinessException("Stripe configuration is missing (Secret Key).");
        }
        return RequestOptions.builder().setApiKey(secretKey).build();
    }

    private String resolveOrderCode(Session session) {
        if (session.getClientReferenceId() != null) return session.getClientReferenceId();
        Map<String, String> meta = session.getMetadata();
        return meta != null ? meta.get(META_ORDER_CODE) : null;
    }

    private String normalizeCurrency(String currencyCode) {
        if (isBlank(currencyCode)) {
            throw new BusinessException("Currency is missing for the Stripe transaction.");
        }
        return currencyCode.trim().toUpperCase();
    }

    /** Stripe giới hạn độ dài tên sản phẩm — cắt cho gọn thay vì để API từ chối cả đơn. */
    private String safeProductName(String desc) {
        if (desc == null || desc.isBlank()) return "Tuition";
        return desc.length() > 250 ? desc.substring(0, 250) : desc;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** Credential keys chuẩn dùng chung với TuitionPaymentGatewayResolver khi build map từ JSON. */
    public static final class CredentialKeys {
        public static final String SECRET_KEY = KEY_SECRET_KEY;
        public static final String WEBHOOK_SECRET = KEY_WEBHOOK_SECRET;
        public static final String PUBLISHABLE_KEY = KEY_PUBLISHABLE_KEY;
        private CredentialKeys() {}
    }
}
