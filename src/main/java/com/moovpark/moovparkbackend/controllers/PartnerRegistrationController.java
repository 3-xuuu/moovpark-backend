package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.utils.AuditChangeContext;
import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.dto.request.CreatePaymentIntentRequest;
import com.moovpark.moovparkbackend.dto.request.GenerateTuitionChargeRequest;
import com.moovpark.moovparkbackend.dto.request.RegistrationRequest;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.RegistrationResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.EnrollmentExitService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.TuitionChargeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/partner/registrations")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES')")
@Tag(name = "Partner - Registrations", description = "Registration management & Invoice confirmation")
public class PartnerRegistrationController {

    private final RegistrationService registrationService;
    private final EnrollmentExitService enrollmentExitService;
    private final PartnerService partnerService;
    private final CallerContextService callerContextService;
    private final TuitionChargeService tuitionChargeService;
    private final FinanceSettingsService financeSettingsService;

    /**
     * @deprecated Tra ve TOAN BO requests + dropdown data. FE migrate sang
     *             {@link #pageRequests} (chi page requests) — dropdown data
     *             goi 1 lan rieng (chua co endpoint rieng, FE co the cache).
     */
    @Deprecated
    @Operation(summary = "[DEPRECATED] List registration forms with dropdown — use /page instead")
    @GetMapping
    public ResponseEntity<RegistrationResponse.RegisterFormPage> listRegisterForm(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(registrationService.listRegisterForm(getPartnerId(user)));
    }

    @Operation(summary = "Paginated registration requests + optional search (student/parent/class name)")
    @GetMapping("/page")
    public ResponseEntity<Page<RegistrationResponse.RegistrationSummary>> pageRequests(
            @RequestParam(required = false, defaultValue = "") String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                registrationService.pageRequests(getPartnerId(user), search, pageable));
    }

    @Operation(summary = "Get single registration request detail")
    @GetMapping("/{id}")
    public ResponseEntity<RegistrationResponse.RegistrationSummary> getRequest(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(registrationService.getRequest(id, getPartnerId(user)));
    }

    @Operation(summary = "Full detail + payment/invoice info (for management view)")
    @GetMapping("/{id}/detail")
    public ResponseEntity<RegistrationResponse.RegistrationDetail> getRegistrationDetail(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(registrationService.getRegistrationDetail(id, getPartnerId(user)));
    }

    @Operation(summary = "Save (create) a registration request")
    @PostMapping
    public ResponseEntity<Void> saveRequest(
            @Valid @RequestBody RegistrationRequest request,
            @AuthenticationPrincipal User user) {
        registrationService.saveRequest(request, getPartnerId(user));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /**
     * ROLE-AUDIT Đợt F1 (23/09/2026): hẹp còn owner-only — trước đây kế thừa
     * class-level {@code @PreAuthorize} (gồm cả RECEPTION/SALES). Hard-delete
     * đơn đăng ký là hành động phá huỷ dữ liệu, nặng hơn các thao tác khác của
     * RECEPTION/SALES trong controller này (xem/tạo/duyệt) — chỉ chủ trường mới
     * nên gọi được. Status guard (PAID/CONFIRMED chặn) nằm ở tầng service, xem
     * {@link RegistrationService#deleteRequest}.
     */
    @Operation(summary = "Delete a registration request (owner-only, PENDING/CANCELLED chỉ)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRequest(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        registrationService.deleteRequest(id, getPartnerId(user));
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Approve a pending registration (PENDING at PAID)",
            description = "Approving reserves a seat, so it is blocked when the class is full. " +
                    "Only the school owner may pass capacityOverrideReason to approve over capacity."
    )
    @PatchMapping("/{id}/approve")
    public ResponseEntity<Void> approve(
            @PathVariable Integer id,
            @RequestParam(required = false) String capacityOverrideReason,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        boolean wantsOverride = capacityOverrideReason != null && !capacityOverrideReason.isBlank();
        if (wantsOverride && !callerContextService.resolve(user).isOwner()) {
            throw new ForbiddenException("Only the school owner can approve a registration over class capacity.");
        }
        registrationService.approve(id, getPartnerId(user), wantsOverride ? capacityOverrideReason : null);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Reject a pending registration (PENDING at CANCELLED)")
    @PatchMapping("/{id}/reject")
    public ResponseEntity<Void> reject(
            @PathVariable Integer id,
            @RequestParam String reason,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        registrationService.reject(id, getPartnerId(user), reason);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Extend the seat hold of an approved order that is still awaiting payment",
            description = "Adds hours to the hold (from now if it already ran out but was not yet released)."
    )
    @PatchMapping("/{id}/extend-hold")
    public ResponseEntity<Void> extendSeatHold(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "72") int hours,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        registrationService.extendSeatHold(id, getPartnerId(user), hours);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Cancel an approved order that is still awaiting payment (PAID → CANCELLED)",
            description = "Cancels the unpaid tuition charge and any payment links, and tells the parent. " +
                    "A parent who still pays an old link ends up in the unapplied-payments list."
    )
    @PatchMapping("/{id}/cancel-awaiting")
    public ResponseEntity<Void> cancelAwaitingPayment(
            @PathVariable Integer id,
            @RequestParam String reason,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        registrationService.cancelAwaitingPayment(id, getPartnerId(user), reason);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Cancel a CONFIRMED registration (student dropout)",
            description = "Transitions CONFIRMED → CANCELLED, revokes the bundled MoovPass keys " +
                    "(scanned ones too — scan history is kept), marks the student as withdrawn from the class and reverses " +
                    "ALL of the revenue, so it is only for a registration entered by mistake before any session was attended. " +
                    "Once the student has attended, use POST /api/partner/enrollments/exit instead."
    )
    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancelConfirmed(
            @PathVariable Integer id,
            @RequestParam String reason,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        enrollmentExitService.assertFullReversalAllowed(id);
        registrationService.cancelConfirmed(id, getPartnerId(user), reason);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Confirm invoice: upload proof of payment and mark as PAID")
    // L9: thêm ACCOUNTANT (method-level đè class-level). Người bấm được vẫn do
    //   finance_settings.confirmRoles quyết định (assertCanConfirmPayments ngay bên dưới).
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    @PostMapping(value = "/confirm-invoice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> confirmInvoice(
            @Valid @RequestPart("invoice") ConfirmInvoiceRequest request,
            @RequestPart(value = "proof", required = false) MultipartFile proof,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        // Đợt B: root cấu hình role được "đã nhận tiền" (finance_settings) — chạy sau route role.
        financeSettingsService.assertCanConfirmPayments(user);
        registrationService.confirmInvoice(request, proof, getPartnerId(user), user);
        AuditChangeContext.record("registration.status", RegistrationStatus.PAID, RegistrationStatus.CONFIRMED);
        AuditChangeContext.record("payment.amount", null, request.amount());
        AuditChangeContext.record("payment.method", null, request.effectiveMethod());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Tạo link thanh toán online (PayOS) cho đơn đã PAID — gửi phụ huynh tự trả")
    @PostMapping("/{id}/payment-intent")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(
            @PathVariable Integer id,
            @Valid @RequestBody CreatePaymentIntentRequest request,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        return ResponseEntity.ok(registrationService.createPaymentIntent(id, request, getPartnerId(user), user));
    }

    @Operation(summary = "Chọn gói học phí cho đơn đã PAID — sinh khoản thu (Pha 2) cho phụ huynh tự trả")
    @PostMapping("/{id}/tuition-charge")
    public ResponseEntity<Void> generateTuitionCharge(
            @PathVariable Integer id,
            @Valid @RequestBody GenerateTuitionChargeRequest request,
            @AuthenticationPrincipal User user) {
        assertCanSettlePayments(user);
        tuitionChargeService.generateForRegistration(id, getPartnerId(user),
                request.tuitionPlanId(), request.discountAmount(), request.discountReason(), user);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    /**
     * Tách vai (separation of duties): SALES chốt deal (WON + sinh đơn PENDING) nhưng
     * KHÔNG được tự xác nhận vòng đời thanh toán của chính đơn đó — nếu không, một người
     * vừa tạo doanh thu vừa xác nhận tiền = tự thu cho mình, không ai đối chứng.
     *
     * <p>Chủ trường + các role khác (ACCOUNTANT / RECEPTION / ACADEMIC) không bị chặn:
     * lỗ hổng cần bịt là người sinh deal xác nhận chính deal đó, không phải phân quyền
     * kế toán chi tiết.</p>
     */
    private void assertCanSettlePayments(User user) {
        if (callerContextService.resolve(user).isSales()) {
            throw new ForbiddenException(
                    "SALES staff cannot settle registration payments (separation of duties).");
        }
    }
}
