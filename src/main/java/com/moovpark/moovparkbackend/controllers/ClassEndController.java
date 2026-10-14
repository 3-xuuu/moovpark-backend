package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ClassEndRequests.CompleteRequest;
import com.moovpark.moovparkbackend.dto.response.ClassEndResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ClassEndService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Rà soát cuối khoá (docs/VONG_DOI_HOC_VIEN_PLAN.md L4). Cùng nhóm route với bảo lưu / chuyển lớp
 * ({@code /api/partner/enrollments/**}); chi nhánh chỉ đụng được lớp của mình và cần uỷ quyền {@code MANAGE_STUDENTS}.
 */
@RestController
@RequestMapping("/api/partner/enrollments/class-end")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
@Tag(name = "Class end review", description = "End-of-course attendance review and completion results")
public class ClassEndController {

    private final ClassEndService classEndService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    @Operation(summary = "Cohort classes past their end date whose completion results are not confirmed yet")
    @GetMapping("/pending")
    public List<PendingEnd> pending(@AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return classEndService.pending(ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Attendance of every active student against the completion threshold, with the suggested result")
    @GetMapping("/{classId}")
    public EndReview review(@PathVariable Integer classId, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return classEndService.review(classId, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Confirm completion results for the class; overrides pick a result by hand for single students")
    @PostMapping("/{classId}/complete")
    public CompleteResult complete(@PathVariable Integer classId, @Valid @RequestBody(required = false) CompleteRequest request,
                                   @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return classEndService.complete(classId, request, ctx.rootId(), branchOf(ctx), user.getId());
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
