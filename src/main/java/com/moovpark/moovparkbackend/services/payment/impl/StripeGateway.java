package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TransactionQueryable;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.stripe.Stripe;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * StripeGateway — Checkout Session API (one-time payment mode).
 *
 * WHY mode=PAYMENT thay vì SUBSCRIPTION?
 * -> Project hiện dùng "subscription" theo nghĩa nội bộ (gia hạn quota), KHÔNG
 *    dùng Stripe billing cycle. Mỗi lần renew = 1 đơn one-time. Lý do:
 *    - Linh hoạt với multi-currency (giá VN khác giá SG), Stripe Subscription
 *      cố định 1 currency/product khó migrate.
 *    - Backend tự lo cycle qua subscriptionExpiry → đơn giản hơn, không phải
 *      đồng bộ webhook invoice.payment_succeeded.
 *
 * WHY giữ @PostConstruct init Stripe.apiKey?
 * -> Stripe SDK dùng static field global, không phải instance config. Set 1 lần
 *    lúc startup. Nếu nhiều gateway dùng Stripe (vd Stripe Connect cho marketplace
 *    sau này) → đặt init ở 1 chỗ tránh race.
 */
@Component
@Slf4j
public class StripeGateway implements PaymentGateway, TransactionQueryable {

    /**
     * WHY 2 key chấp nhận đồng thời "sessionId" và "session_id"?
     * -> "sessionId" = quy ước nội bộ (camelCase Java). "session_id" = key Stripe
     *    inject vào successUrl placeholder {CHECKOUT_SESSION_ID}. Controller có
     *    thể đẩy raw query string từ redirect URL vào → khỏi phải normalize lại.
     */
    public static final String KEY_SESSION_ID = "sessionId";
    public static final String KEY_SESSION_ID_SNAKE = "session_id";

    @Value("${app.stripe.secret-key}")
    private String secretKey;

    @Value("${app.stripe.success-url}")
    private String successUrl;

    @Value("${app.stripe.cancel-url}")
    private String cancelUrl;

    @PostConstruct
    void init() {
        if (secretKey == null || secretKey.isBlank()) {
            log.warn("Stripe secret-key missing — gateway will throw at runtime when used");
            return;
        }
        Stripe.apiKey = secretKey;
        log.info("Stripe SDK initialized");
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.STRIPE;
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
        if (req.currency() == null || req.currency().isBlank()) {
            throw new BusinessException("Stripe requires an explicit currency (e.g. SGD, USD)");
        }
        // Stripe API yêu cầu currency lowercase. Đừng để caller phải nhớ —
        // gateway tự normalize.
        String currency = req.currency().toLowerCase();

        // WHY chèn {CHECKOUT_SESSION_ID} placeholder vào successUrl?
        // -> Stripe sẽ thay placeholder bằng session ID thật khi redirect user về.
        //    FE đọc từ URL → POST lên BE để verify. Nếu app config đã có
        //    placeholder rồi → append tiếp gây dup; check trước.
        String finalSuccessUrl = appendSessionPlaceholder(successUrl);

        try {
            SessionCreateParams.Builder builder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(finalSuccessUrl)
                    .setCancelUrl(cancelUrl)
                    .setClientReferenceId(req.orderId())
                    .addLineItem(SessionCreateParams.LineItem.builder()
                            .setQuantity(1L)
                            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                    .setCurrency(currency)
                                    .setUnitAmount(req.amount())
                                    .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                            .setName(safeProductName(req))
                                            .setDescription(safeProductDescription(req))
                                            .build())
                                    .build())
                            .build());

            // Metadata để webhook tra cứu lại context: planName, billingPeriod, partnerId...
            // WHY luôn put orderId vào metadata dù đã setClientReferenceId?
            // -> Stripe API trả về `client_reference_id` nullable, có khi null
            //    với 1 vài event type. Duplicate vào metadata = belt-and-suspenders.
            builder.putMetadata("orderId", req.orderId());
            if (req.metadata() != null) {
                req.metadata().forEach((k, v) -> {
                    if (k != null && v != null) builder.putMetadata(k, v);
                });
            }

            Session session = Session.create(builder.build());

            log.info("Stripe checkout: orderId={}, sessionId={}, amount={} {}",
                    req.orderId(), session.getId(), req.amount(), currency.toUpperCase());
            return PaymentInitResult.of(PaymentProvider.STRIPE, session.getUrl(), session.getId());

        } catch (Exception ex) {
            // WHY catch generic Exception?
            // -> Stripe SDK throws StripeException (checked) + còn IOException
            //    khi network fail. Đóng gói vào BusinessException để controller
            //    có handler chung. Log chi tiết để debug.
            log.error("Stripe checkout creation failed: orderId={}", req.orderId(), ex);
            throw new BusinessException("Could not create the Stripe checkout: " + ex.getMessage());
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // VERIFY CALLBACK
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * Verify Stripe session bằng cách retrieve trực tiếp từ Stripe API.
     *
     * WHY retrieve thay vì tin payload?
     * -> Cả 2 entry point (FE fallback callback + webhook) đều có thể bị tamper.
     *    Webhook đã verify signature ở controller layer, nhưng vẫn nên retrieve
     *    để lấy payment_status mới nhất (race với "complete nhưng chưa paid").
     *    Cost: 1 API call/đơn — chấp nhận được, không phải hot path.
     */
    @Override
    public PaymentVerification verifyCallback(Map<String, String> rawParams) {
        if (rawParams == null || rawParams.isEmpty()) {
            return PaymentVerification.invalid("Empty callback payload");
        }
        String sessionId = rawParams.getOrDefault(KEY_SESSION_ID,
                rawParams.get(KEY_SESSION_ID_SNAKE));
        if (sessionId == null || sessionId.isBlank()) {
            return PaymentVerification.invalid("Missing Stripe sessionId");
        }
        ensureConfigured();

        final Session session;
        try {
            session = Session.retrieve(sessionId);
        } catch (Exception ex) {
            log.error("Stripe session retrieval failed: sessionId={}", sessionId, ex);
            return PaymentVerification.invalid("Failed to retrieve Stripe session: " + ex.getMessage());
        }

        return resolveOutcome(session);
    }

    /**
     * Map Session đã retrieve → PaymentVerification chuẩn. Tách khỏi verifyCallback
     * (thay vì inline) để logic phân nhánh test được trực tiếp bằng cách dựng
     * Session qua setter — KHÔNG cần gọi Stripe API thật hay mock static.
     *
     * WHY status="open" trả INVALID chứ không phải FAILED?
     * -> FAILED = markInvoiceTerminal = trạng thái CUỐI, không xử lý lại được.
     *    Session Stripe sống tới 24h — "open" chỉ là "user chưa trả xong", họ có
     *    thể quay lại link cũ trả tiếp. Từng có bug: FE gọi callback lúc user bấm
     *    back (status vẫn open) → invoice khoá FAILED → lúc user quay lại trả
     *    thật, webhook "checkout.session.completed" tới applyPaidInvoice thấy
     *    FAILED (terminal) → bị chặn, tiền đã trừ nhưng gói không lên. Vì hệ
     *    thống KHÔNG hoàn tiền, lỗi này biến thành tranh chấp thẳng với khách,
     *    không có van xả. INVALID = giữ nguyên invoice, đợi lần callback/webhook
     *    sau xử lý dứt điểm — đúng ngữ nghĩa "chưa xác định được kết cục".
     */
    PaymentVerification resolveOutcome(Session session) {
        // Extract orderId: ưu tiên clientReferenceId, fallback metadata
        String orderId = session.getClientReferenceId();
        if (orderId == null && session.getMetadata() != null) {
            orderId = session.getMetadata().get("orderId");
        }
        if (orderId == null) {
            return PaymentVerification.invalid("No orderId in Stripe session");
        }

        String status = session.getStatus();             // "open" | "complete" | "expired"
        String paymentStatus = session.getPaymentStatus(); // "paid" | "unpaid" | "no_payment_required"
        String paymentIntent = session.getPaymentIntent();

        // WHY check cả status="complete" + paymentStatus="paid"?
        // -> "complete" = checkout flow xong, NHƯNG user có thể chọn phương thức
        //    "pay later" (bank transfer pending) → paymentStatus="unpaid".
        //    Phải đợi cả 2 mới chắc đã có tiền.
        if ("complete".equals(status) && "paid".equals(paymentStatus)) {
            // Stripe amount_total đã ở smallest unit, không cần chia
            long paid = session.getAmountTotal() != null ? session.getAmountTotal() : 0L;
            return PaymentVerification.success(orderId, paymentIntent, paid, status);
        }
        if ("expired".equals(status)) {
            return PaymentVerification.failed(orderId, status, "Stripe session expired");
        }
        return PaymentVerification.invalid(
                "Stripe session not completed: orderId=" + orderId + ", status=" + status
                        + ", paymentStatus=" + paymentStatus);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // QUERY TRANSACTION — đối soát chủ động khi webhook miss
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * WHY dùng providerOrderRef (Stripe sessionId) thay vì tự tra cứu theo orderId?
     * -> Đã xác minh trực tiếp SDK stripe-java: Session.list() KHÔNG filter được
     *    theo client_reference_id (SessionListParams.Builder chỉ có
     *    customer/paymentIntent/subscription/status/created/paymentLink), và
     *    Session không có static search(). Session.retrieve(id) là API DUY NHẤT
     *    tra lại 1 session — nên caller (PaymentServiceImpl) phải tự truyền
     *    sessionId đã snapshot lúc checkout (InvoiceSubscription.stripeSessionId).
     *    Gateway KHÔNG tự query DB — giữ đúng vai "adapter" (xem PaymentGateway
     *    javadoc), tránh phụ thuộc ngược vào tầng persistence.
     */
    @Override
    public PaymentVerification queryTransaction(String orderId, LocalDateTime originalTxnDate, String clientIp,
                                                  String providerOrderRef) {
        if (providerOrderRef == null || providerOrderRef.isBlank()) {
            // Invoice tạo trước khi có cột stripe_session_id, hoặc checkout tạo
            // xong nhưng crash trước khi kịp lưu sessionId — không có cách nào
            // tra lại. INVALID = giữ nguyên invoice, KHÔNG đánh FAILED oan.
            return PaymentVerification.invalid(
                    "Reconcile Stripe: thiếu sessionId cho orderId=" + orderId);
        }
        ensureConfigured();

        final Session session;
        try {
            session = Session.retrieve(providerOrderRef);
        } catch (Exception ex) {
            // Lỗi mạng/timeout/sessionId không tồn tại → KHÔNG đổi trạng thái,
            // để lần reconcile sau hoặc webhook xử lý — cùng nguyên tắc với
            // VnPayGateway.queryTransaction.
            log.error("Stripe session retrieval failed (reconcile): sessionId={}, orderId={}",
                    providerOrderRef, orderId, ex);
            return PaymentVerification.invalid("Reconcile Stripe error: " + ex.getMessage());
        }
        return resolveOutcome(session);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private void ensureConfigured() {
        if (secretKey == null || secretKey.isBlank()) {
            throw new BusinessException("Stripe is not configured. Please contact an admin.");
        }
    }

    /** Thêm placeholder Stripe sẽ thay khi redirect — chỉ khi config chưa có sẵn. */
    private String appendSessionPlaceholder(String url) {
        if (url == null) return null;
        if (url.contains("{CHECKOUT_SESSION_ID}")) return url;
        String sep = url.contains("?") ? "&" : "?";
        return url + sep + "session_id={CHECKOUT_SESSION_ID}";
    }

    /**
     * WHY product name max 250 ký tự?
     * -> Giới hạn cứng của Stripe Checkout. Truncate để tránh API reject 400.
     *    Tên sản phẩm là field user thấy → ưu tiên rõ ràng > đầy đủ.
     */
    private String safeProductName(PaymentInitRequest req) {
        String desc = req.description();
        if (desc == null || desc.isBlank()) {
            return "MoovPark Order " + req.orderId();
        }
        // Stripe ProductData.name max 250
        return desc.length() > 250 ? desc.substring(0, 250) : desc;
    }

    private String safeProductDescription(PaymentInitRequest req) {
        // ProductData.description max 1000 — đơn giản trả description hoặc
        // fallback orderId. Caller có thể truyền cùng giá trị với name.
        String desc = req.description();
        if (desc == null || desc.isBlank()) return "Order " + req.orderId();
        return desc.length() > 1000 ? desc.substring(0, 1000) : desc;
    }
}
