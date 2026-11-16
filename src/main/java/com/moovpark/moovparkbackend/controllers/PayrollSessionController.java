package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PayrollSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Buổi chờ xác nhận để trả lương giáo viên theo buổi (A10-01/Q16). Học vụ và chủ xác nhận ngoại lệ (quên check-in, dạy thay) kèm
 * lý do; kế toán xem danh sách để biết vì sao một giáo viên thiếu buổi.
 */
@RestController
@RequestMapping("/api/partner/payroll/sessions")
@RequiredArgsConstructor
@Tag(name = "Payroll sessions", description = "Teaching sessions waiting for confirmation before per-session pay")
public class PayrollSessionController {

    private static final String READ = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','ACCOUNTANT')";
    private static final String WRITE = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";

    private final PayrollSessionService service;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    public record ConfirmRequest(Integer paidTeacherId, @NotBlank String reason) {}

    @Operation(summary = "Ended sessions without a teacher check-in or a confirmation, for a month (default: this month)")
    @GetMapping("/pending")
    @PreAuthorize(READ)
    public List<PayrollSessionService.PendingSession> pending(@RequestParam(required = false) String month,
                                                              @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        YearMonth period;
        try {
            period = month == null ? YearMonth.now() : YearMonth.parse(month);
        } catch (java.time.format.DateTimeParseException ex) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("Month must be in yyyy-MM format.");
        }
        return service.pending(ctx.rootId(), branchOf(ctx), period);
    }

    @Operation(summary = "Confirm a session for payroll (forgotten check-in or substitute teacher); a reason is mandatory")
    @PostMapping("/{scheduleId}/confirm")
    @PreAuthorize(WRITE)
    public Map<String, Object> confirm(@PathVariable Integer scheduleId, @Valid @RequestBody ConfirmRequest request,
                                       @AuthenticationPrincipal User user) {
        CallerContext ctx = scope(user);
        var saved = service.confirm(ctx.rootId(), branchOf(ctx), scheduleId, request.paidTeacherId(), request.reason(), user.getId());
        return Map.of("scheduleId", saved.getClassScheduleId(), "paidTeacherId", saved.getPaidTeacherId());
    }

    private CallerContext scope(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.persona().isTenant()) throw new ForbiddenException("Only school staff can manage payroll sessions.");
        Integer branch = branchOf(ctx);
        if (branch != null) delegationGuard.assertDelegated(branch, DelegatedCapability.PREPARE_BRANCH_PAYROLL);
        return ctx;
    }

    private static Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
