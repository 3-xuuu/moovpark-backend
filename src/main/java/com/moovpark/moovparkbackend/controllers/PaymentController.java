package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.UpgradeRequest;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CheckoutResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.VnPayIpnInterceptor;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.impl.StripeGateway;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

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
 */
@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Payment", description = "Unified payment endpoint (VNPAY + Stripe via Strategy)")
public class PaymentController {

    private final PaymentService paymentService;
    private final PartnerService partnerService;
    private final PaymentAuditLogger auditLogger;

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
        return ResponseEntity.ok(paymentService.initSubscriptionCheckout(
                partnerId, request.planName(), request.effectiveBillingPeriod(),
                request.centerCount(), request.invoice(), request.promoCode(),
                extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for top-up Partner slots (prorated)")
    @PostMapping("/checkout/top-up")
    public ResponseEntity<CheckoutResult> checkoutTopUp(
            @RequestParam int additionalPartners,
            @RequestParam(required = false) String promoCode,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        return ResponseEntity.ok(paymentService.initTopUpCheckout(
                partnerId, additionalPartners, promoCode, extractClientIp(httpRequest)));
    }

    @Operation(summary = "Init checkout for top-up student blocks (500 students each, prorated)")
    @PostMapping("/checkout/top-up-students")
    public ResponseEntity<CheckoutResult> checkoutStudentTopUp(
            @RequestParam int additionalBlocks,
            @RequestParam(required = false) String promoCode,
            @AuthenticationPrincipal User user,
            HttpServletRequest httpRequest) {
        Integer partnerId = getPartnerId(user);
        return ResponseEntity.ok(paymentService.initStudentTopUpCheckout(
                partnerId, additionalBlocks, promoCode, extractClientIp(httpRequest)));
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
    public ResponseEntity<CallbackResult> callbackStripe(@RequestParam String sessionId) {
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
     */
    @Operation(summary = "Stripe webhook endpoint (Stripe server gọi)")
    @PostMapping("/webhook/stripe")
    public ResponseEntity<?> stripeWebhook(
            @RequestBody String payload,
            @RequestHeader("Stripe-Signature") String sigHeader) {
        try {
            Event event = Webhook.constructEvent(payload, sigHeader, stripeWebhookSecret);
            if ("checkout.session.completed".equals(event.getType())) {
                Session session = (Session) event.getDataObjectDeserializer().getObject().orElse(null);
                if (session != null) {
                    Map<String, String> params = Map.of(StripeGateway.KEY_SESSION_ID, session.getId());
                    CallbackResult result = paymentService.handleCallback(PaymentProvider.STRIPE, params);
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

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────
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
