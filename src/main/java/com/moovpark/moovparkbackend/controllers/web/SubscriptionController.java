package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.UpgradeRequest;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * SubscriptionController — quản lý gói dịch vụ + payment gateway.
 *
 * WHY tách riêng thay vì mở rộng VnPayController?
 * -> VnPayController hiện tại xử lý flow "đăng ký partner mới".
 *    Subscription upgrade là domain riêng: partner đã tồn tại,
 *    có thêm Stripe (quốc tế) bên cạnh VNPay (Việt Nam).
 *    Tách controller giúp routing rõ ràng và dễ bảo trì.
 */
@RestController
@RequestMapping("/api/subscription")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Subscription", description = "Plan upgrade management with VNPay & Stripe")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final PartnerService partnerService;

    @Value("${app.stripe.webhook-secret}")
    private String stripeWebhookSecret;

    // ===================================================
    // PUBLIC: Pricing & Current Plan
    // ===================================================

    @Operation(summary = "Get subscription overview: current plan + all available plans with pricing")
    @GetMapping("/plans")
    public ResponseEntity<SubscriptionOverview> getPlans(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(subscriptionService.getOverview(getPartnerId(user)));
    }

    // ===================================================
    // VNPAY CHECKOUT (Việt Nam)
    // ===================================================

    @Operation(summary = "Create VNPay checkout URL for plan upgrade (Vietnam)")
    @PostMapping("/checkout/vnpay")
    public ResponseEntity<CheckoutResult> checkoutVnPay(
            @Valid @RequestBody UpgradeRequest request,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(
                subscriptionService.createVnPayCheckout(request.planName(), getPartnerId(user), httpRequest));
    }

    // ===================================================
    // STRIPE CHECKOUT (International)
    // ===================================================

    @Operation(summary = "Create Stripe Checkout Session for plan upgrade (International)")
    @PostMapping("/checkout/stripe")
    public ResponseEntity<CheckoutResult> checkoutStripe(
            @Valid @RequestBody UpgradeRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.createStripeCheckout(request.planName(), getPartnerId(user)));
    }

    // ===================================================
    // STRIPE WEBHOOK
    // ===================================================

    /**
     * WHY endpoint riêng cho Stripe webhook?
     * -> Stripe gửi event qua POST body (raw JSON) + Stripe-Signature header.
     *    Cần verify signature trước khi xử lý — khác hoàn toàn VNPay (query params).
     */
    @Operation(summary = "Stripe webhook endpoint (called by Stripe)")
    @PostMapping("/webhook/stripe")
    public ResponseEntity<?> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, stripeWebhookSecret);

            if ("checkout.session.completed".equals(event.getType())) {
                Session session = (Session) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (session != null) {
                    subscriptionService.handleStripeSuccess(session.getId());
                    log.info("Stripe webhook processed: sessionId={}", session.getId());
                }
            }

            return ResponseEntity.ok(Map.of("received", true));
        } catch (Exception ex) {
            log.error("Stripe webhook verification failed", ex);
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    // ===================================================
    // VNPAY SUCCESS CALLBACK (reuse from existing IPN flow)
    // ===================================================

    /**
     * WHY thêm endpoint confirm riêng cho subscription?
     * -> VnPayController.ipn() hiện tại tạo account mới.
     *    Subscription upgrade chỉ cần đổi plan, không tạo account.
     *    Client gọi endpoint này sau khi VNPay redirect về.
     */
    @Operation(summary = "Confirm VNPay subscription payment (called after VNPay redirect)")
    @PostMapping("/confirm/vnpay")
    public ResponseEntity<?> confirmVnPay(@RequestParam String orderId) {
        subscriptionService.handleVnPaySuccess(orderId);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ===================================================
    // HELPERS
    // ===================================================

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
