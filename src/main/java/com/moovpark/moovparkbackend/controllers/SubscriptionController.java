package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.InvoiceInfo;
import com.moovpark.moovparkbackend.dto.response.PlanUsageResponse;
import com.moovpark.moovparkbackend.dto.response.PublicInvoiceResponses.InvoiceRequestView;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.FlexibleAddonService;
import com.moovpark.moovparkbackend.dto.request.FlexibleAddonRequests.ActivateTalentTrialRequest;
import com.moovpark.moovparkbackend.dto.response.FlexibleAddonResponses.EntitlementView;
import com.moovpark.moovparkbackend.models.enums.FlexibleAddonCode;
import com.moovpark.moovparkbackend.services.points.PointsAccessGuard;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.moovpark.moovparkbackend.dto.request.SubscriptionRequests.DowngradeRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
    private final FlexibleAddonService flexibleAddonService;
    private final PointsAccessGuard pointsAccessGuard;

    @Operation(summary = "Get subscription overview: current plan + all available plans with pricing")
    @GetMapping("/plans")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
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
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<TopUpPreview> previewTopUp(
            @RequestParam int additionalPartners,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.previewTopUp(additionalPartners, getPartnerId(user)));
    }

    @Operation(summary = "Preview prorated cost for adding student blocks (500 students each, read-only)")
    @GetMapping("/top-up/students/preview")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<StudentTopUpPreview> previewStudentTopUp(
            @RequestParam int additionalBlocks,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.previewStudentTopUp(additionalBlocks, getPartnerId(user)));
    }

    /**
     * Usage + limit hien tai theo goi — FE dung de disable nut "Them" + hien badge
     * gioi han tren cac man student/teacher/staff/class/course/bank/event/moovpass.
     */
    @Operation(summary = "Get current plan usage vs limits (for FE quota mirror)")
    @GetMapping("/plan-usage")
    // L14: HR đọc được — trang Tuyển dụng lấy allowRecruitment từ đây để hiện banner kích
    //   hoạt Talent. Trước đây HR nhận 403 → usage=null → trang tưởng "không bị chặn", bấm
    //   tạo tin mới thì BE báo lỗi (assertEntitled). Nhân viên khác vẫn 403.
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','HR')")
    public ResponseEntity<PlanUsageResponse> getPlanUsage(@AuthenticationPrincipal User user) {
        Integer partnerId = getPartnerId(user);
        return ResponseEntity.ok(PlanUsageResponse.from(
                quotaValidator.snapshot(partnerId),
                flexibleAddonService.hasEntitlement(partnerId, FlexibleAddonCode.TALENT_NETWORK),
                flexibleAddonService.hasEntitlement(partnerId, FlexibleAddonCode.WEBSITE_CUSTOM_DOMAIN),
                pointsAccessGuard.isAvailable(partnerId)));
    }

    @Operation(summary = "Get Website/Talent add-on entitlement status for the current tenant")
    @GetMapping("/addons")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<List<EntitlementView>> getAddons(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(flexibleAddonService.getEntitlements(getPartnerId(user)));
    }

    @Operation(summary = "Opt in and start the one-time 12-month Talent trial")
    @PostMapping("/addons/talent/trial")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<EntitlementView> activateTalentTrial(
            @Valid @RequestBody ActivateTalentTrialRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(flexibleAddonService.activateTalentTrial(
                getPartnerId(user), Boolean.TRUE.equals(request.renewalTermsAccepted()), request.termsVersion()));
    }

    @Operation(summary = "Cancel an add-on at the end of its current period")
    @PostMapping("/addons/{addonCode}/cancel")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<EntitlementView> cancelAddon(
            @PathVariable String addonCode,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(flexibleAddonService.cancelAtPeriodEnd(
                getPartnerId(user), FlexibleAddonCode.parse(addonCode)));
    }

    // ──────────────────── CENTER tự xem/quản lý hóa đơn subscription ────────────────────

    /**
     * Lịch sử các gói center này đã mua (subscription invoices của chính mình).
     *
     * WHY đặt ở /api/subscription (partner-scoped) thay vì /api/admin/subscription/invoices?
     *   AdminInvoiceController khóa hasRole('SYSTEM_ADMIN') — chỉ admin hệ thống xem
     *   TẤT CẢ invoice. Endpoint này dành cho CHÍNH center xem đơn của mình:
     *   partnerId lấy từ token đăng nhập → không thể xem đơn center khác.
     */
    @Operation(summary = "Lịch sử gói đã mua của center đang đăng nhập")
    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACCOUNTANT')")
    public ResponseEntity<List<InvoiceRequestView>> getMyInvoices(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(subscriptionService.getMySubscriptionInvoices(getPartnerId(user)));
    }

    /**
     * Center tự yêu cầu xuất hóa đơn cho 1 đơn đã mua — ngay trong dashboard,
     * KHÔNG cần link email. Service guard ownership (đơn phải thuộc center này).
     */
    @Operation(summary = "Yêu cầu xuất hóa đơn cho 1 đơn của center (in-app)")
    @PostMapping("/invoices/{orderId}/invoice-request")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACCOUNTANT')")
    public ResponseEntity<InvoiceRequestView> requestInvoice(
            @PathVariable String orderId,
            @Valid @RequestBody InvoiceInfo info,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                subscriptionService.submitInvoiceRequestAsPartner(getPartnerId(user), orderId, info));
    }

    @Operation(summary = "PDF của 1 hóa đơn subscription thuộc center đang đăng nhập")
    @GetMapping(value = "/invoices/{orderId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACCOUNTANT')")
    public ResponseEntity<byte[]> getInvoicePdf(
            @PathVariable String orderId,
            @AuthenticationPrincipal User user) {
        byte[] pdf = subscriptionService.renderMyInvoicePdf(getPartnerId(user), orderId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"invoice-" + orderId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @Operation(summary = "Schedule a plan downgrade for the end of the current period")
    @PostMapping("/downgrade")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<DowngradeScheduled> scheduleDowngrade(
            @Valid @RequestBody DowngradeRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(subscriptionService.scheduleDowngrade(getPartnerId(user), request.planName()));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
