package com.moovpark.moovparkbackend.controllers;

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

import java.util.HashMap;
import java.util.Map;

/**
 * SubscriptionController — quản lý gói dịch vụ + payment gateway.
 *
 * WHY tách riêng thay vì mở rộng VnPayController?
 * -> VnPayController hiện tại xử lý flow "đăng ký partner mới".
 *    Subscription upgrade là domain riêng: partner đã tồn tại,
 *    có thêm Stripe (quốc tế) bên cạnh VNPay (Việt Nam).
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
    // Pricing & Checkout
    // ===================================================

    @Operation(summary = "Get subscription overview: current plan + all available plans with pricing")
    @GetMapping("/plans")
    public ResponseEntity<SubscriptionOverview> getPlans(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(subscriptionService.getOverview(getPartnerId(user)));
    }

    @Operation(summary = "Create VNPay checkout URL for plan upgrade (Vietnam)")
    @PostMapping("/checkout/vnpay")
    public ResponseEntity<CheckoutResult> checkoutVnPay(
            @Valid @RequestBody UpgradeRequest request,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(
                subscriptionService.createVnPayCheckout(
                        request.planName(), request.effectiveBillingPeriod(),
                        request.centerCount(), getPartnerId(user), httpRequest));
    }

    @Operation(summary = "Create Stripe Checkout Session for plan upgrade (International)")
    @PostMapping("/checkout/stripe")
    public ResponseEntity<CheckoutResult> checkoutStripe(
            @Valid @RequestBody UpgradeRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.createStripeCheckout(
                        request.planName(), request.effectiveBillingPeriod(),
                        request.centerCount(), getPartnerId(user)));
    }

    // ===================================================
    // TOP-UP — mua thêm Partner slot giữa cycle (proration)
    // ===================================================

    /**
     * Preview giá top-up — không tạo invoice, chỉ tính proration.
     *
     * WHY GET với query param thay vì POST body?
     * -> Read-only, không side effect, có thể cache nếu cần. RESTful semantics.
     */
    @Operation(summary = "Preview prorated cost for adding Partner slots (read-only)")
    @GetMapping("/top-up/preview")
    public ResponseEntity<TopUpPreview> previewTopUp(
            @RequestParam int additionalPartners,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.previewTopUp(additionalPartners, getPartnerId(user)));
    }

    @Operation(summary = "Create VNPay checkout for top-up Partner slots (Vietnam)")
    @PostMapping("/top-up/vnpay")
    public ResponseEntity<CheckoutResult> topUpVnPay(
            @RequestParam int additionalPartners,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        return ResponseEntity.ok(
                subscriptionService.createTopUpVnPayCheckout(
                        additionalPartners, getPartnerId(user), httpRequest));
    }

    @Operation(summary = "Create Stripe checkout for top-up Partner slots (International)")
    @PostMapping("/top-up/stripe")
    public ResponseEntity<CheckoutResult> topUpStripe(
            @RequestParam int additionalPartners,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.createTopUpStripeCheckout(
                        additionalPartners, getPartnerId(user)));
    }

    // ===================================================
    // VNPay Callbacks — 3 endpoints cho 3 scenarios
    // ===================================================

    /**
     * Callback được frontend gọi SAU KHI user được VNPay redirect về.
     *
     * WHY POST thay vì GET?
     * -> Frontend gom tất cả vnp_* params từ URL redirect, POST lên để
     *    backend verify đầy đủ (signature, amount, status...). POST phù hợp vì
     *    đây là "action trigger", không phải "query resource".
     *
     * WHY public (no auth)?
     * -> User có thể logout/session expired khi trở về từ gateway. Backend
     *    verify bằng signature từ VNPay đã đủ để chứng minh payment hợp lệ.
     *    Không cần JWT.
     */
    @Operation(summary = "Confirm VNPay payment after redirect (called by frontend)")
    @PostMapping("/callback/vnpay")
    public ResponseEntity<CallbackResult> callbackVnPay(@RequestBody Map<String, String> params) {
        return ResponseEntity.ok(subscriptionService.handleVnPayCallback(params));
    }

    /**
     * VNPay IPN endpoint cho subscription orders.
     *
     * WHY endpoint riêng với /api/vnpay/ipn?
     * -> /api/vnpay/ipn (VnPayController) xử lý flow đăng ký mới (legacy).
     *    Endpoint này dành riêng subscription. Nếu muốn VNPay cấu hình chỉ 1 IPN URL,
     *    VnPayController sẽ tự route based on orderId prefix (xem VnPayController fix).
     */
    @Operation(summary = "VNPay IPN endpoint for subscription (server-to-server)")
    @GetMapping("/ipn/vnpay")
    public ResponseEntity<Map<String, String>> ipnVnPay(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        for (String paramName : request.getParameterMap().keySet()) {
            String paramValue = request.getParameter(paramName);
            if (paramValue != null && !paramValue.isEmpty()) {
                params.put(paramName, paramValue);
            }
        }
        CallbackResult result = subscriptionService.handleVnPayCallback(params);

        // VNPay IPN response format: RspCode + Message
        String rspCode = switch (result.status()) {
            case "UPGRADED", "ALREADY_PROCESSED" -> "00";
            case "INVALID" -> "97"; // invalid signature/data
            case "CANCELLED" -> "02"; // already confirmed (cancelled)
            default -> "99"; // unknown error
        };
        return ResponseEntity.ok(Map.of("RspCode", rspCode, "Message", result.message()));
    }

    // ===================================================
    // Stripe Callbacks
    // ===================================================

    /**
     * Fallback callback cho dev/local khi Stripe webhook không reach được.
     *
     * WHY cần fallback ngoài webhook?
     * -> Stripe webhook không gửi đến localhost được. Dev bị stuck ở PENDING.
     *    Frontend gọi endpoint này với session_id (từ URL redirect) → backend
     *    retrieve session từ Stripe API và verify status.
     */
    @Operation(summary = "Confirm Stripe payment after redirect (fallback for webhook)")
    @PostMapping("/callback/stripe")
    public ResponseEntity<CallbackResult> callbackStripe(@RequestParam String sessionId) {
        return ResponseEntity.ok(subscriptionService.handleStripeCallback(sessionId));
    }

    /**
     * Stripe webhook endpoint — production flow.
     *
     * WHY separate từ /callback/stripe?
     * -> Webhook verify bằng signature header từ Stripe, khác với callback thông thường.
     */
    @Operation(summary = "Stripe webhook endpoint (called by Stripe servers)")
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
                    CallbackResult result = subscriptionService.handleStripeCallback(session.getId());
                    log.info("Stripe webhook processed: sessionId={}, status={}",
                            session.getId(), result.status());
                }
            }

            return ResponseEntity.ok(Map.of("received", true));
        } catch (Exception ex) {
            log.error("Stripe webhook verification failed", ex);
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    // ===================================================
    // HELPERS
    // ===================================================

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
