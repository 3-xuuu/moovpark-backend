package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.*;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.ClassCancellationService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.EnrollmentChangeService;
import com.moovpark.moovparkbackend.services.EnrollmentExitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Bảo lưu, quay lại, chuyển lớp và xem trước nghỉ học do nhân viên thực hiện (docs/VONG_DOI_HOC_VIEN_PLAN.md L2).
 * Phạm vi lấy từ token: chi nhánh chỉ đụng được lớp của mình và cần uỷ quyền {@code MANAGE_STUDENTS}.
 */
@RestController
@RequestMapping("/api/partner/enrollments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
@Tag(name = "Enrollment changes", description = "Freeze, resume, transfer and withdraw preview")
public class EnrollmentChangeController {

    private final EnrollmentChangeService changeService;
    private final EnrollmentExitService exitService;
    private final ClassCancellationService classCancellationService;
    private final com.moovpark.moovparkbackend.services.MakeupService makeupService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    @Operation(summary = "Put a student on hold (freeze): the seat is released, remaining sessions are kept")
    @PostMapping("/freeze")
    public EnrollmentChangeResult freeze(@Valid @RequestBody FreezeRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return changeService.freeze(request, ctx.rootId(), branchOf(ctx), user.getId(), ctx.isOwner());
    }

    @Operation(summary = "Bring a frozen student back into the class (needs a free seat)")
    @PostMapping("/unfreeze")
    public EnrollmentChangeResult unfreeze(@Valid @RequestBody UnfreezeRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return changeService.unfreeze(request, ctx.rootId(), branchOf(ctx), user.getId(), ctx.isOwner());
    }

    @Operation(summary = "Quote remaining session value and tuition difference before transferring")
    @GetMapping("/transfer-preview")
    public TransferPreview transferPreview(@RequestParam Integer studentId,@RequestParam Integer fromClassId,
            @RequestParam Integer toClassId,@RequestParam(required=false) Integer tuitionPlanId,@AuthenticationPrincipal User user) {
        CallerContext ctx=scoped(user);
        return changeService.transferPreview(studentId,fromClassId,toClassId,tuitionPlanId,ctx.rootId(),branchOf(ctx));
    }

    @Operation(summary = "Move a student to another class of the same center; the remaining sessions move with them")
    @PostMapping("/transfer")
    public EnrollmentChangeResult transfer(@Valid @RequestBody TransferRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return changeService.transfer(request, ctx.rootId(), branchOf(ctx), user.getId(), ctx.isOwner());
    }

    @Operation(summary = "Withdraw a student from a class: no refund by default; optionally give part of the tuition back "
            + "as wallet points or record a refund made outside the system. Unused sessions are forfeited.")
    @PostMapping("/exit")
    public ExitResult exit(@Valid @RequestBody ExitRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return exitService.exit(request, ctx.rootId(), branchOf(ctx), user.getId(), ctx.isOwner());
    }

    @Operation(summary = "Start or resume class cancellation (owner only); close only after every enrollment and open order is handled")
    @PostMapping("/cancel-class")
    public ClassCancelResult cancelClass(@Valid @RequestBody CancelClassRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can cancel a class.");
        }
        return classCancellationService.cancel(request.classId(), request.reason(), ctx.rootId(), branchOf(ctx), user.getId());
    }

    @GetMapping("/class-cancellations/{classId}")
    public ClassCancellationStatus cancellationStatus(@PathVariable Integer classId,@AuthenticationPrincipal User user) {
        CallerContext ctx=scoped(user);
        return classCancellationService.status(classId,ctx.rootId(),branchOf(ctx));
    }

    @Operation(summary = "Students on hold whose hold ends within 7 days or is overdue; staff must follow up, nothing is cancelled automatically")
    @GetMapping("/frozen-attention")
    public java.util.List<FrozenEnrollmentItem> frozenAttention(@AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return changeService.frozenNeedingAttention(ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Makeup rights of a student (excused absences and sessions cancelled by the center)")
    @GetMapping("/makeup/rights")
    public java.util.List<com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto> makeupRights(
            @RequestParam Integer studentId, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return makeupService.rightsOf(studentId, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Grant a manual make-up right when a leave request was sent too late")
    @PostMapping("/makeup/rights/manual")
    public com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto grantManualMakeup(
            @Valid @RequestBody ManualMakeupRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return makeupService.grantManual(request.studentId(), request.scheduleId(), ctx.rootId(), branchOf(ctx));
    }

    public record ManualMakeupRequest(
            @jakarta.validation.constraints.NotNull Integer studentId,
            @jakarta.validation.constraints.NotNull Integer scheduleId) {}

    @Operation(summary = "Sessions a makeup right can be booked into (same course, another class, free seat)")
    @GetMapping("/makeup/rights/{id}/options")
    public java.util.List<com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupOption> makeupOptions(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        makeupService.rightInScope(id, ctx.rootId(), branchOf(ctx));
        return makeupService.options(id);
    }

    @Operation(summary = "Book a makeup right into a session on behalf of the parent")
    @PostMapping("/makeup/rights/{id}/book")
    public com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto bookMakeup(
            @PathVariable Integer id, @Valid @RequestBody MakeupBookRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        makeupService.rightInScope(id, ctx.rootId(), branchOf(ctx));
        return makeupService.book(id, request.scheduleId(), true);
    }

    @Operation(summary = "Cancel the booking of a makeup right before the session starts")
    @DeleteMapping("/makeup/rights/{id}/booking")
    public com.moovpark.moovparkbackend.dto.response.MakeupResponses.MakeupRightDto cancelMakeupBooking(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        makeupService.rightInScope(id, ctx.rootId(), branchOf(ctx));
        return makeupService.cancelBooking(id);
    }

    @Operation(summary = "Preview of withdrawing a student: used / remaining sessions and a suggested value (nothing is saved)")
    @GetMapping("/withdraw-preview")
    public WithdrawPreview withdrawPreview(@RequestParam Integer studentId, @RequestParam Integer classId,
                                           @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return changeService.withdrawPreview(studentId, classId, ctx.rootId(), branchOf(ctx));
    }

    private CallerContext scoped(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (branchOf(ctx) != null) {
            delegationGuard.assertDelegated(branchOf(ctx), DelegatedCapability.MANAGE_STUDENTS);
        }
        return ctx;
    }

    /** Chi nhánh của caller; null nếu caller ở trung tâm mẹ. */
    private Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
