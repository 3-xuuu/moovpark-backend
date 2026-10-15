package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.GuaranteeRequests.OutcomeRequest;
import com.moovpark.moovparkbackend.dto.request.GuaranteeRequests.RedeemRequest;
import com.moovpark.moovparkbackend.dto.response.GuaranteeResponses.GuaranteeDto;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.OutputGuaranteeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Cam kết đầu ra (docs/VONG_DOI_HOC_VIEN_PLAN.md L4). Phía nhân viên dùng chung nhóm route bảo lưu / chuyển lớp
 * ({@code /api/partner/enrollments/**}); phía phụ huynh ở {@code /api/app/guarantees} chỉ xem cam kết của con mình.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Output guarantees", description = "Course outcome guarantees with a free retake when the result is not reached")
public class OutputGuaranteeController {

    private final OutputGuaranteeService service;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "Output guarantees of the school, or of one class")
    @GetMapping("/api/partner/enrollments/guarantees")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<GuaranteeDto> list(@RequestParam(required = false) Integer classId,
                                   @RequestParam(required = false) GuaranteeStatus status,
                                   @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return service.list(ctx.rootId(), branchOf(ctx), classId, status);
    }

    @Operation(summary = "Record whether the student reached the guaranteed result; a miss with all conditions met grants a free retake")
    @PutMapping("/api/partner/enrollments/guarantees/{id}/outcome")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public GuaranteeDto outcome(@PathVariable Integer id, @Valid @RequestBody OutcomeRequest request,
                                @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return service.recordOutcome(id, request, ctx.rootId(), branchOf(ctx), user.getId());
    }

    @Operation(summary = "Use the free retake: enrol the student into a class of the same course without payment")
    @PostMapping("/api/partner/enrollments/guarantees/{id}/redeem")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public GuaranteeDto redeem(@PathVariable Integer id, @Valid @RequestBody RedeemRequest request,
                               @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return service.redeem(id, request.classId(), ctx.rootId(), branchOf(ctx), user.getId());
    }

    @Operation(summary = "Output guarantees of the parent's children")
    @GetMapping("/api/app/guarantees")
    @PreAuthorize("hasRole('PARENT')")
    public List<GuaranteeDto> forParent(@AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        return service.forParent(parent.getId());
    }

    private CallerContext scoped(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (branchOf(ctx) != null) {
            delegationGuard.assertDelegated(branchOf(ctx), DelegatedCapability.MANAGE_STUDENTS);
        }
        return ctx;
    }

    private Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
