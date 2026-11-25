package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.*;
import com.moovpark.moovparkbackend.dto.response.GuestOrderResponses.*;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.GuestOrderService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * GuestOrderController — Public + Admin endpoints cho đặt vé khách vãng lai.
 *
 * WHY 2 prefix?
 * → /api/public/tenants/{slug}/... : Public, không cần auth. Khách web truy cập.
 * → /api/admin/guest-orders/...    : Admin, cần auth. Partner quản lý đơn hàng.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Guest Orders", description = "Walk-in ticket ordering for web visitors")
public class GuestOrderController {

    private final GuestOrderService guestOrderService;
    private final PartnerService partnerService;
    private final FinanceSettingsService financeSettingsService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final ClientIpResolver ipResolver;

    // ==========================================
    // PUBLIC: Khách web đặt vé
    // ==========================================

    @Operation(summary = "Get ticket options + bank info for a venue (public, no auth)")
    @GetMapping("/api/public/tenants/{slug}/tickets")
    public ResponseEntity<PublicTicketInfo> getTicketInfo(@PathVariable String slug) {
        return ResponseEntity.ok(guestOrderService.getPublicTicketInfo(slug));
    }

    @Operation(summary = "Create a guest order / walk-in ticket (public, no auth)")
    @PostMapping("/api/public/tenants/{slug}/orders")
    public ResponseEntity<GuestOrderCreatedResponse> createOrder(
            HttpServletRequest http,
            @PathVariable String slug,
            @Valid @RequestBody CreateGuestOrderRequest request) {
        // Per-IP cap: each accepted order is a PENDING row the center has to triage (TC-J-165).
        if (!rateLimiter.tryAcquirePublicIntake(ipResolver.resolve(http), "guest_order")) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        return ResponseEntity.ok(guestOrderService.createOrder(slug, request));
    }

    @Operation(summary = "Create online payment link (PayOS) for a pending guest order (public, no auth)")
    @PostMapping("/api/public/guest-orders/{orderId}/payment-intent")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(@PathVariable Integer orderId) {
        return ResponseEntity.ok(guestOrderService.createPaymentIntent(orderId));
    }

    @Operation(summary = "Get pass + QR for a confirmed order (public, no auth, lookup by orderCode)")
    @GetMapping("/api/public/passes/{orderCode}")
    public ResponseEntity<GuestOrderPassView> getPassView(@PathVariable String orderCode) {
        return ResponseEntity.ok(guestOrderService.getPassesByOrderCode(orderCode));
    }

    // ==========================================
    // ADMIN: Partner quản lý đơn hàng
    // ==========================================

    @Operation(summary = "List guest orders for current partner")
    @GetMapping("/api/admin/guest-orders")
    public ResponseEntity<Page<GuestOrderSummary>> getOrders(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(guestOrderService.getOrders(partnerId, status, page, size));
    }

    @Operation(summary = "Confirm a guest order (mark as paid/confirmed)")
    @PutMapping("/api/admin/guest-orders/{id}/confirm")
    public ResponseEntity<Void> confirmOrder(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody(required = false) ConfirmGuestOrderRequest request) {
        financeSettingsService.assertCanConfirmPayments(user);
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        guestOrderService.confirmOrder(id, partnerId,
                request != null ? request : ConfirmGuestOrderRequest.empty(), user.getId());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Update guest order status")
    @PutMapping("/api/admin/guest-orders/{id}/status")
    public ResponseEntity<Void> updateStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateGuestOrderStatusRequest request) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        guestOrderService.updateOrderStatus(id, partnerId, request);
        return ResponseEntity.ok().build();
    }

    /**
     * WHY POST (không phải PUT)? Resend = side-effect mỗi lần gọi (gửi 1 email mới),
     * không idempotent theo nghĩa REST. POST đúng semantic hơn.
     */
    @Operation(summary = "Resend MoovPass email for a confirmed guest order")
    @PostMapping("/api/admin/guest-orders/{id}/resend-email")
    public ResponseEntity<Void> resendEmail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        guestOrderService.resendPassEmail(id, partnerId);
        return ResponseEntity.ok().build();
    }
}
