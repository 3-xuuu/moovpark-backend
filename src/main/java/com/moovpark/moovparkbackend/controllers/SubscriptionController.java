package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PlanUsageResponse;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * SubscriptionController — chỉ còn READ endpoints.
 *
 * WHY tách rõ READ vs ACTION?
 * -> Action thanh toán (checkout/callback) đã chuyển sang /api/payments với
 *    PaymentController. /api/subscription giờ chỉ cung cấp data để FE render
 *    pricing UI. Endpoints CRUD/payment → /api/payments.
 */
@RestController
@RequestMapping("/api/subscription")
@RequiredArgsConstructor
@Tag(name = "Subscription", description = "Plan/pricing read-only endpoints")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final PartnerService partnerService;
    private final PlanQuotaValidator quotaValidator;

    @Operation(summary = "Get subscription overview: current plan + all available plans with pricing")
    @GetMapping("/plans")
    public ResponseEntity<SubscriptionOverview> getPlans(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(subscriptionService.getOverview(getPartnerId(user)));
    }

    /**
     * Preview giá top-up — read-only, không tạo invoice.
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

    /**
     * Usage + limit hien tai theo goi — FE dung de disable nut "Them" + hien badge
     * gioi han tren cac man student/teacher/staff/class/course/bank/event/moovpass.
     */
    @Operation(summary = "Get current plan usage vs limits (for FE quota mirror)")
    @GetMapping("/plan-usage")
    public ResponseEntity<PlanUsageResponse> getPlanUsage(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                PlanUsageResponse.from(quotaValidator.snapshot(getPartnerId(user))));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
