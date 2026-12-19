package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.UpgradeRequest;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AiCreditPurchase;
import com.moovpark.moovparkbackend.security.VnPayIpnInterceptor;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.MoovAppIpnForwarder;
import com.moovpark.moovparkbackend.services.payment.PaymentAdminAlertService;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentCallbackRateLimiter;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.impl.PayPalGateway;
import com.moovpark.moovparkbackend.services.payment.impl.StripeGateway;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.model.checkout.SessionCollection;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionListParams;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.math.BigDecimal;

/**
 * PaymentController — endpoint THỐNG NHẤT cho mọi gateway.
 *
 * WHY tách riêng /api/payments thay vì giữ /api/subscription?
 * -> /api/subscription giờ chỉ còn read (overview, preview). Mọi action liên quan
 *    tiền tệ → /api/payments — nghĩa rõ ràng, dễ phân quyền/audit.
 *
 * Endpoints:
 *   POST /api/payments/checkout/subscription   — upgrade plan
 *   POST /api/payments/checkout/top-up         — mua thêm Partner slot
 *   GET  /api/payments/ipn/vnpay               — IPN từ VNPAY server
 *   POST /api/payments/callback/vnpay          — FE gọi sau redirect (fallback)
 *   POST /api/payments/callback/stripe         — FE gọi với sessionId
 *   POST /api/payments/webhook/stripe          — Stripe server-to-server
 *   POST /api/payments/callback/paypal         — FE gọi với token (PayPal order id)
 *   POST /api/payments/webhook/paypal          — PayPal server-to-server
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment", description = "Unified payment endpoint (VNPAY + PayPal + Stripe via Strategy)")
public class PaymentController {

    private final PaymentService paymentService;
    private final PartnerService partnerService;
    private final PaymentAuditLogger auditLogger;
    private final PaymentAdminAlertService adminAlertService;
    private final PayPalGateway payPalGateway;
    private final ObjectMapper objectMapper;
    private final PaymentCallbackRateLimiter callbackRateLimiter;
    private final MoovAppIpnForwarder moovAppIpnForwarder;

    @Value("${app.stripe.webhook-secret}")
    private String stripeWebhookSecret;

    // ──────────────────────────────────────────────────────────────────────────
    // CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────
    @Operation(summary = "Init checkout for plan upgrade — gateway auto-resolved by Partner.country")
    @PostMapping("/checkout/subscription")
    public ResponseEntity<CheckoutResult> checkoutSubscription(
            @Valid @RequestBody UpgradeRequest request,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, request.expectedProvider());
        return ResponseEntity.ok(paymentService.initSubscriptionCheckout(
                partnerId, request.planName(), request.effectiveBillingPeriod(),
                request.centerCount(), request.invoice(), request.promoCode(),
                request.aiAddonTier(), request.flexibleAddonCodes(),
                Boolean.TRUE.equals(request.talentRenewalTermsAccepted()), request.talentTermsVersion(),
                request.quotedFxRate(), extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for top-up Partner slots (prorated)")
    @PostMapping("/checkout/top-up")
    public ResponseEntity<CheckoutResult> checkoutTopUp(
            @RequestParam int additionalPartners,
            @RequestParam(required = false) String promoCode,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        return ResponseEntity.ok(paymentService.initTopUpCheckout(
                partnerId, additionalPartners, promoCode, quotedFxRate,
                extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for top-up student blocks (500 students each, prorated)")
    @PostMapping("/checkout/top-up-students")
    public ResponseEntity<CheckoutResult> checkoutStudentTopUp(
            @RequestParam int additionalBlocks,
            @RequestParam(required = false) String promoCode,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        return ResponseEntity.ok(paymentService.initStudentTopUpCheckout(
                partnerId, additionalBlocks, promoCode, quotedFxRate,
                extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for a monthly Moov AI add-on tier")
    @PostMapping("/checkout/ai-addon")
    public ResponseEntity<CheckoutResult> checkoutAiAddon(
            @RequestParam String tier,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        return ResponseEntity.ok(paymentService.initAiAddonCheckout(
                partnerId, tier, quotedFxRate, extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init a one-month checkout for a Professional flexible add-on")
    @PostMapping("/checkout/flexible-addon")
    public ResponseEntity<CheckoutResult> checkoutFlexibleAddon(
            @RequestParam String addonCode,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        return ResponseEntity.ok(paymentService.initFlexibleAddonCheckout(
                partnerId, addonCode, quotedFxRate, extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for one-off Moov AI credits")
    @PostMapping({"/checkout/ai-credits", "/checkout/ai-credit-pack"})
    public ResponseEntity<CheckoutResult> checkoutAiCredits(
            @RequestParam(required = false) Integer credits,
            @RequestParam(required = false) String packCode,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        int requestedCredits = credits != null
                ? credits
                : AiCreditPurchase.creditsFromPurchaseCode(packCode);
        return ResponseEntity.ok(paymentService.initAiCreditCheckout(
                partnerId, requestedCredits, quotedFxRate, extractClientIp(httpRequest)));
    }

    /** Body tuỳ chọn của nạp ví: thông tin hoá đơn VAT nếu trung tâm cần hoá đơn lúc nhận tiền. */
    public record TalentWalletCheckoutRequest(
            @jakarta.validation.Valid com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo invoice) {}

    @Operation(summary = "Init checkout to top up the Center Credit Wallet (prepaid, non-refundable)")
    @PostMapping("/checkout/talent-wallet")
    public ResponseEntity<CheckoutResult> checkoutTalentWallet(
            @RequestParam long amount,
            @RequestParam boolean termsAccepted,
            @RequestParam(required = false) BigDecimal quotedFxRate,
            @RequestParam(required = false) String expectedProvider,
            @RequestBody(required = false) @jakarta.validation.Valid TalentWalletCheckoutRequest body,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        // Không có điều khoản đồng ý thì không tạo đơn: ví không hoàn tiền nên phải đồng ý rõ ràng.
        if (!termsAccepted) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("TALENT_WALLET_TERMS_REQUIRED",
                    "You must accept the non-refundable wallet terms before topping up.");
        }
        Integer partnerId = getPartnerId(user);
        paymentService.ensureProviderUnchanged(partnerId, expectedProvider);
        return ResponseEntity.ok(paymentService.initTalentWalletCheckout(
                partnerId, amount, body == null ? null : body.invoice(), quotedFxRate, extractClientIp(httpRequest)));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // VNPAY callbacks
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * IPN endpoint — VNPAY server gọi server-to-server. SOURCE OF TRUTH.
     *
     * WHY response format {RspCode, Message}?
     * -> Spec VNPAY 2.1.0: nếu không trả đúng format, VNPAY coi như fail và retry
     *    IPN nhiều lần → idempotency check (đã PAID) phải trả "00" để VNPAY dừng.
     */
    @Operation(summary = "VNPAY IPN (server-to-server) — primary source of truth")
    @GetMapping("/ipn/vnpay")
    public ResponseEntity<Map<String, String>> ipnVnPay(HttpServletRequest request) {
        Map<String, String> params = extractQueryParams(request);
        // Terminal VNPAY dùng chung với moov-app: IPN của đơn moov-app chuyển sang moov-app, không chạm invoice của ta (xem MoovAppIpnForwarder).
        if (moovAppIpnForwarder.handles(params.get("vnp_TxnRef"))) {
            Map<String, String> relayed = moovAppIpnForwarder.forward(request.getQueryString());
            auditLogger.logIpnInbound("VNPAY_MOOVAPP", params.get("vnp_TxnRef"),
                    (String) request.getAttribute(VnPayIpnInterceptor.ATTR_SOURCE_IP),
                    Boolean.TRUE.equals(request.getAttribute(VnPayIpnInterceptor.ATTR_IP_ALLOWED)),
                    params, relayed.get("RspCode"), relayed.get("Message"));
            return ResponseEntity.ok(relayed);
        }
        CallbackResult result = paymentService.handleCallback(PaymentProvider.VNPAY, params);

        // Map status nội bộ → RspCode chuẩn VNPAY 2.1.0.
        // WHY RspCode KHÔNG phản ánh "payment thành công hay không"?
        // -> RspCode chỉ trả lời "merchant đã NHẬN & XỬ LÝ IPN đúng chưa". Một GD
        //    user huỷ (CANCELLED) vẫn là "00" vì ta đã ghi nhận thành công. VNPAY
        //    dùng mã này để quyết định CÓ RETRY IPN hay không — sai mã = retry vô hạn.
        // Bảng mã: 00=confirm success | 01=order not found | 02=already confirmed
        //          04=invalid amount | 97=invalid checksum | 99=unknown error
        String rspCode = switch (result.status()) {
            case "UPGRADED", "CANCELLED", "FAILED" -> "00"; // order tồn tại, đã ghi nhận IPN
            case "ALREADY_PROCESSED" -> "02";               // đơn đã confirm trước đó (idempotent)
            case "NOT_FOUND" -> "01";                       // orderId không tồn tại
            case "AMOUNT_INVALID" -> "04";                  // chữ ký đúng nhưng sai số tiền
            case "INVALID" -> "97";                         // sai chữ ký HMAC-SHA512
            default -> "99";                                // lỗi không xác định
        };
        String message = result.message();

        // Audit chiều IPN nhận lại — yêu cầu go-live VNPAY: lưu IP + data + RspCode
        // tối thiểu 2 tháng. sourceIp/ipAllowed lấy từ attribute do interceptor set,
        // tránh resolve X-Forwarded-For lần 2.
        String sourceIp = (String) request.getAttribute(VnPayIpnInterceptor.ATTR_SOURCE_IP);
        Boolean ipAllowed = (Boolean) request.getAttribute(VnPayIpnInterceptor.ATTR_IP_ALLOWED);
        auditLogger.logIpnInbound(PaymentProvider.VNPAY.name(), params.get("vnp_TxnRef"),
                sourceIp, Boolean.TRUE.equals(ipAllowed), params, rspCode, message);

        return ResponseEntity.ok(Map.of("RspCode", rspCode, "Message", message));
    }

    /**
     * Fallback callback từ FE — sau khi user được VNPAY redirect về.
     *
     * WHY public no auth?
     * -> User có thể logout/session expired khi quay về từ gateway. Verify đã được
     *    đảm bảo bởi HMAC-SHA512 signature từ VNPAY, không cần JWT.
     */
    @Operation(summary = "VNPAY return callback (FE gửi params nhận từ redirect URL)")
    @PostMapping("/callback/vnpay")
    public ResponseEntity<CallbackResult> callbackVnPay(@RequestBody Map<String, String> params) {
        return ResponseEntity.ok(paymentService.handleCallback(PaymentProvider.VNPAY, params));
    }

    /**
     * Đối soát chủ động 1 đơn qua querydr — đội vận hành/admin gọi khi nghi IPN miss.
     *
     * WHY chỉ SYSTEM_ADMIN? -> Đây là thao tác ops chạm tới tiền (có thể đánh dấu
     * 1 invoice thành PAID). Giới hạn quyền cao nhất, tránh lạm dụng.
     */
    @Operation(summary = "Reconcile 1 đơn qua VNPAY querydr (admin) — fallback khi IPN miss")
    @PostMapping("/reconcile/{orderId}")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<CallbackResult> reconcile(@PathVariable String orderId,
                                                     HttpServletRequest httpRequest) {
        return ResponseEntity.ok(paymentService.reconcileOrder(orderId, extractClientIp(httpRequest)));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // STRIPE callbacks
    // ──────────────────────────────────────────────────────────────────────────

    @Operation(summary = "Stripe return callback (FE gửi sessionId từ redirect URL) — dev fallback")
    @PostMapping("/callback/stripe")
    public ResponseEntity<CallbackResult> callbackStripe(@RequestParam String sessionId,
                                                         HttpServletRequest httpRequest) {
        requireCallbackQuota(PaymentProvider.STRIPE, httpRequest);
        Map<String, String> params = Map.of(StripeGateway.KEY_SESSION_ID, sessionId);
        return ResponseEntity.ok(paymentService.handleCallback(PaymentProvider.STRIPE, params));
    }

    /**
     * Stripe webhook — production source of truth.
     *
     * WHY verify signature TRỰC TIẾP ở controller thay vì trong gateway?
     * -> Stripe.Webhook.constructEvent() cần raw body string + signature header,
     *    không thể pass-through qua Map<String,String>. Controller verify để
     *    đảm bảo event hợp lệ, sau đó extract sessionId → đẩy vào gateway.verify
     *    (sẽ retrieve lại session để cross-check status).
     *
     * Event types xử lý:
     *   checkout.session.completed / .expired → CÙNG 1 đường (handleSessionEvent):
     *     gateway tự retrieve lại session mới nhất rồi tự phân loại outcome —
     *     không cần tin trực tiếp payload webhook (đã verify signature nhưng vẫn
     *     retrieve để tránh race "event cũ tới sau event mới").
     *   charge.dispute.created → CHỈ cảnh báo admin (handleDisputeEvent), KHÔNG
     *     tự động đổi trạng thái invoice — hệ thống không có luồng hoàn tiền,
     *     và dispute là quyết định của ngân hàng chủ thẻ, không phải MoovPark.
     *   Event khác → bỏ qua, vẫn ack 200 (Stripe coi non-200 là "chưa nhận",
     *     sẽ retry vô ích nếu ta trả lỗi cho event mình cố tình không quan tâm).
     */
    @Operation(summary = "Stripe webhook endpoint (Stripe server gọi)")
    @PostMapping("/webhook/stripe")
    public ResponseEntity<?> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader,
            HttpServletRequest httpRequest) {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, stripeWebhookSecret);
            switch (event.getType()) {
                case "checkout.session.completed", "checkout.session.expired" ->
                        handleSessionEvent(event, httpRequest);
                case "charge.dispute.created" -> handleDisputeEvent(event);
                default -> { /* event khác — không xử lý, vẫn ack 200 */ }
            }
            return ResponseEntity.ok(Map.of("received", true));
        } catch (Exception ex) {
            log.error("Stripe webhook verification failed", ex);
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private void handleSessionEvent(Event event, HttpServletRequest httpRequest) {
        Session session = (Session) event.getDataObjectDeserializer().getObject().orElse(null);
        if (session == null) return;

        Map<String, String> params = Map.of(StripeGateway.KEY_SESSION_ID, session.getId());
        CallbackResult result = paymentService.handleCallback(PaymentProvider.STRIPE, params);
        log.info("Stripe webhook processed: eventType={}, sessionId={}, status={}",
                event.getType(), session.getId(), result.status());

        // Audit chiều IPN nhận lại — mirror payment_ipn_log của VNPAY (§ ipnVnPay).
        // ipAllowed=true cố định: Stripe không có whitelist IP như VNPAY, xác thực
        // đã qua HMAC signature ở Webhook.constructEvent() phía trên.
        auditLogger.logIpnInbound(PaymentProvider.STRIPE.name(), session.getClientReferenceId(),
                extractClientIp(httpRequest), true,
                Map.of("stripeSessionId", session.getId(), "eventType", event.getType()),
                result.status(), result.message());
    }

    /**
     * WHY chỉ log + mail, KHÔNG tự động mark FAILED / hạ gói?
     * -> Dispute do ngân hàng chủ thẻ khởi tạo, không phải quyết định của
     *    MoovPark — và có thể sai/gian lận từ phía người mua. Tự động cắt dịch
     *    vụ 1 center đang dùng hợp lệ chỉ vì 1 dispute (chưa có kết quả cuối)
     *    là quá tay. Admin cần tự xem + phản hồi bằng chứng trên Stripe Dashboard.
     */
    private void handleDisputeEvent(Event event) {
        Dispute dispute = (Dispute) event.getDataObjectDeserializer().getObject().orElse(null);
        if (dispute == null) return;

        String orderId = resolveOrderIdByPaymentIntent(dispute.getPaymentIntent());
        log.warn("Stripe dispute created: chargeId={}, paymentIntent={}, orderId={}, reason={}",
                dispute.getCharge(), dispute.getPaymentIntent(), orderId, dispute.getReason());
        adminAlertService.notifyDisputeCreated(
                "Stripe", orderId, dispute.getCharge(), dispute.getAmount(), dispute.getCurrency(), dispute.getReason());
    }

    /**
     * Dispute chỉ mang paymentIntent, không mang orderId nội bộ trực tiếp. Tra
     * ngược qua Session.list(payment_intent=...) — filter NÀY Stripe có hỗ trợ
     * (khác client_reference_id, xem StripeGateway.queryTransaction javadoc) —
     * để mail cảnh báo có orderId đối chiếu luôn, đỡ admin phải tự tra Stripe
     * Dashboard. Best-effort: null (không throw, không chặn alert) nếu tra hụt.
     */
    private String resolveOrderIdByPaymentIntent(String paymentIntentId) {
        if (paymentIntentId == null) return null;
        try {
            SessionCollection sessions = Session.list(
                    SessionListParams.builder().setPaymentIntent(paymentIntentId).setLimit(1L).build());
            return sessions.getData().stream().findFirst().map(Session::getClientReferenceId).orElse(null);
        } catch (Exception ex) {
            log.warn("Không tra được orderId từ paymentIntent={}: {}", paymentIntentId, ex.getMessage());
            return null;
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PAYPAL callbacks
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * FE gọi sau khi PayPal redirect về ({@code ?provider=paypal&token=...&PayerID=...}).
     *
     * <p>WHY public no auth? Giống VNPAY/Stripe: session có thể đã hết khi khách quay về.
     * Không cần tin FE — gateway tự GET order từ PayPal bằng credential của MoovPark,
     * orderId nội bộ lấy từ custom_id do chính BE đặt lúc tạo order.</p>
     */
    @Operation(summary = "PayPal return callback (FE gửi token = PayPal order id) — capture + apply")
    @PostMapping("/callback/paypal")
    public ResponseEntity<CallbackResult> callbackPayPal(@RequestParam String token,
                                                         HttpServletRequest httpRequest) {
        requireCallbackQuota(PaymentProvider.PAYPAL, httpRequest);
        Map<String, String> params = Map.of(PayPalGateway.KEY_TOKEN, token);
        return ResponseEntity.ok(paymentService.handleCallback(PaymentProvider.PAYPAL, params));
    }

    /**
     * PayPal webhook — nguồn sự thật khi khách đóng trình duyệt sau khi approve.
     *
     * <p>Event xử lý:</p>
     * <ul>
     *   <li>CHECKOUT.ORDER.APPROVED / CHECKOUT.ORDER.COMPLETED → resource là order.</li>
     *   <li>PAYMENT.CAPTURE.* → resource là capture, order id nằm ở
     *       supplementary_data.related_ids.order_id.</li>
     *   <li>CUSTOMER.DISPUTE.CREATED → CHỈ cảnh báo admin, giống Stripe dispute.</li>
     * </ul>
     * <p>Mọi nhánh order đều đi chung handleCallback → gateway đọc lại order mới nhất và
     * capture nếu cần, không tin trạng thái trong payload (event có thể tới lệch thứ tự).</p>
     *
     * <p>WHY trả 400 khi chữ ký sai? PayPal retry event non-2xx tới 3 ngày — event giả
     * thì không sao, event thật lỗi verify tạm thời (mạng tới PayPal) sẽ được gửi lại.</p>
     */
    @Operation(summary = "PayPal webhook endpoint (PayPal server gọi)")
    @PostMapping("/webhook/paypal")
    public ResponseEntity<?> payPalWebhook(@RequestBody String payload,
                                           @RequestHeader HttpHeaders headers,
                                           HttpServletRequest httpRequest) {
        if (!payPalGateway.verifyWebhookSignature(headers, payload)) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid PayPal webhook signature"));
        }
        try {
            JsonNode event = objectMapper.readTree(payload);
            String eventType = event.path("event_type").asText();
            JsonNode resource = event.path("resource");
            switch (eventType) {
                case "CHECKOUT.ORDER.APPROVED", "CHECKOUT.ORDER.COMPLETED" ->
                        handlePayPalOrderEvent(eventType, resource.path("id").asText(null), httpRequest);
                case "PAYMENT.CAPTURE.COMPLETED", "PAYMENT.CAPTURE.DENIED",
                     "PAYMENT.CAPTURE.DECLINED", "PAYMENT.CAPTURE.PENDING" ->
                        handlePayPalOrderEvent(eventType,
                                resource.path("supplementary_data").path("related_ids").path("order_id").asText(null),
                                httpRequest);
                case "CUSTOMER.DISPUTE.CREATED" -> handlePayPalDispute(resource);
                // REFUNDED: resource là refund, capture nằm ở link rel="up".
                // REVERSED: resource chính là capture (chargeback thua / PayPal thu hồi).
                case "PAYMENT.CAPTURE.REFUNDED" -> handlePayPalRefund(eventType, captureIdFromRefund(resource));
                case "PAYMENT.CAPTURE.REVERSED" -> handlePayPalRefund(eventType, resource.path("id").asText(null));
                default -> { /* event khác — không xử lý, vẫn ack 200 */ }
            }
            return ResponseEntity.ok(Map.of("received", true));
        } catch (Exception ex) {
            // Chữ ký đã đúng → lỗi ở đây là lỗi xử lý phía ta. Trả 500 để PayPal gửi lại.
            log.error("PayPal webhook processing failed", ex);
            return ResponseEntity.internalServerError().body(Map.of("error", "processing failed"));
        }
    }

    private void handlePayPalOrderEvent(String eventType, String paypalOrderId, HttpServletRequest httpRequest) {
        if (paypalOrderId == null || paypalOrderId.isBlank()) {
            log.warn("PayPal webhook {} without order id — ignored", eventType);
            return;
        }
        CallbackResult result = paymentService.handleCallback(
                PaymentProvider.PAYPAL, Map.of(PayPalGateway.KEY_TOKEN, paypalOrderId));
        log.info("PayPal webhook processed: eventType={}, paypalOrderId={}, status={}",
                eventType, paypalOrderId, result.status());

        // ipAllowed=true cố định: PayPal không có whitelist IP như VNPAY, xác thực đã qua
        // verify-webhook-signature ở trên.
        auditLogger.logIpnInbound(PaymentProvider.PAYPAL.name(), result.orderId(),
                extractClientIp(httpRequest), true,
                Map.of("paypalOrderId", paypalOrderId, "eventType", eventType),
                result.status(), result.message());
    }

    /**
     * Hoàn tiền/thu hồi: trạng thái capture đọc lại từ PayPal (không tin payload) — hoàn
     * toàn bộ thì invoice → REFUNDED + huỷ hoa hồng; một phần thì chỉ báo admin. Gói của
     * center KHÔNG tự hạ (xem SubscriptionServiceImpl.applyRefund) — admin nhận mail.
     */
    private void handlePayPalRefund(String eventType, String captureId) {
        var info = payPalGateway.inspectCapture(captureId);
        if (info.isEmpty()) {
            // Lỗi tạm thời phía PayPal → ném để trả 500, PayPal gửi lại event.
            throw new IllegalStateException("Cannot inspect PayPal capture " + captureId + " for " + eventType);
        }
        var capture = info.get();
        PaymentService.RefundResult result = paymentService.applyRefund(PaymentProvider.PAYPAL,
                capture.orderId(), capture.fullyRefunded(), eventType + " capture=" + captureId);
        log.warn("PayPal refund processed: eventType={}, captureId={}, orderId={}, captureStatus={}, outcome={}",
                eventType, captureId, capture.orderId(), capture.captureStatus(), result.outcome());
        if (result.outcome() == PaymentService.RefundOutcome.REFUNDED
                || result.outcome() == PaymentService.RefundOutcome.PARTIAL) {
            adminAlertService.notifyRefund("PayPal", result.orderId(), result.partnerId(), result.planName(),
                    capture.captureStatus(), result.outcome() == PaymentService.RefundOutcome.REFUNDED);
        }
    }

    /** Refund resource trỏ về capture qua link rel="up" (…/v2/payments/captures/{id}). */
    private static String captureIdFromRefund(JsonNode refund) {
        for (JsonNode link : refund.path("links")) {
            if ("up".equals(link.path("rel").asText())) {
                String href = link.path("href").asText("");
                int i = href.lastIndexOf("/captures/");
                if (i >= 0) return href.substring(i + "/captures/".length());
            }
        }
        return null;
    }

    /** Cùng lý do với {@link #handleDisputeEvent}: chỉ báo admin, không tự hạ gói. */
    private void handlePayPalDispute(JsonNode dispute) {
        JsonNode txn = dispute.path("disputed_transactions").path(0);
        // invoice_number = invoice_id đặt lúc tạo order = orderId nội bộ.
        String orderId = txn.path("invoice_number").asText(null);
        String captureId = txn.path("seller_transaction_id").asText(null);
        JsonNode amount = dispute.path("dispute_amount");
        String currency = amount.path("currency_code").asText(null);
        Long amountMinor = null;
        if (currency != null && amount.hasNonNull("value")) {
            amountMinor = new BigDecimal(amount.path("value").asText())
                    .multiply(BigDecimal.valueOf(CurrencyResolver.minorUnitsPerMajor(currency)))
                    .longValue();
        }
        String reason = dispute.path("reason").asText(null);
        log.warn("PayPal dispute created: disputeId={}, captureId={}, orderId={}, reason={}",
                dispute.path("dispute_id").asText(), captureId, orderId, reason);
        adminAlertService.notifyDisputeCreated("PayPal", orderId, captureId, amountMinor, currency, reason);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * Callback công khai gọi ra API cổng bằng credential của ta → giới hạn theo IP.
     * IP lấy bằng cùng hàm với audit/IPN (VnPayIpnInterceptor.resolveClientIp).
     */
    private void requireCallbackQuota(PaymentProvider provider, HttpServletRequest request) {
        if (!callbackRateLimiter.tryAcquire(provider.name(), VnPayIpnInterceptor.resolveClientIp(request))) {
            throw new RateLimitedException("Too many payment confirmation requests. Please wait a few minutes.");
        }
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    /** Extract IP, ưu tiên X-Forwarded-For khi đứng sau proxy/load balancer. */
    private String extractClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }

    private Map<String, String> extractQueryParams(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        for (String name : request.getParameterMap().keySet()) {
            String value = request.getParameter(name);
            if (value != null && !value.isEmpty()) {
                params.put(name, value);
            }
        }
        return params;
    }
}
