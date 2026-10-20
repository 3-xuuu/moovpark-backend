package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademicPolicyRequests.PolicyRequest;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.PolicyDto;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.ReportPackSummary;
import com.moovpark.moovparkbackend.dto.response.AcademicPolicyResponses.ResolvedPolicy;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class AcademicPolicyController {
    private static final String READERS = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','ACCOUNTANT')";
    private static final String WRITERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC')";
    /** Công bố: thêm kế toán (A11-03/Q19) — khoá dính tiền chỉ chủ và kế toán công bố được, học vụ chỉ đề xuất. */
    private static final String PUBLISHERS = "hasAnyRole('CENTER','COMPLEX','ACADEMIC','ACCOUNTANT')";
    private final AcademicPolicyService policies;
    private final ReportPackRegistry packs;
    private final CallerContextService contexts;

    @GetMapping("/api/report-packs") @PreAuthorize(READERS)
    public List<ReportPackSummary> packs() { return packs.list(); }

    @PostMapping("/api/report-packs/{key}/apply") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize(PUBLISHERS)
    public PolicyDto apply(@PathVariable String key, @AuthenticationPrincipal User user) {
        CallerContext ctx = rootWriter(user);
        return policies.applyPack(ctx.rootId(), user.getId(), key, moneyAuthorized(ctx));
    }

    @GetMapping("/api/academic-policies") @PreAuthorize(READERS)
    public List<PolicyDto> list(@AuthenticationPrincipal User user) { return policies.list(contexts.resolve(user).rootId()); }

    @PostMapping("/api/academic-policies") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize(WRITERS)
    public PolicyDto create(@Valid @RequestBody PolicyRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = rootWriter(user);
        return policies.create(ctx.rootId(), user.getId(), request);
    }

    @PutMapping("/api/academic-policies/{id}") @PreAuthorize(WRITERS)
    public PolicyDto update(@PathVariable Integer id, @Valid @RequestBody PolicyRequest request, @AuthenticationPrincipal User user) {
        return policies.update(rootWriter(user).rootId(), id, request);
    }

    @PostMapping("/api/academic-policies/{id}/publish") @PreAuthorize(PUBLISHERS)
    public PolicyDto publish(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        CallerContext ctx = rootWriter(user);
        return policies.publish(ctx.rootId(), user.getId(), id, moneyAuthorized(ctx));
    }

    @PostMapping("/api/academic-policies/{id}/new-version") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize(WRITERS)
    public PolicyDto newVersion(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return policies.newVersion(rootWriter(user).rootId(), user.getId(), id);
    }

    @GetMapping("/api/academic-policies/resolved") @PreAuthorize(READERS)
    public ResolvedPolicy resolved(@RequestParam(required = false) Integer branchId,
                                   @RequestParam(required = false) Integer courseId,
                                   @AuthenticationPrincipal User user) {
        CallerContext ctx = contexts.resolve(user);
        Integer branch = branchId == null ? (ctx.isRootNode() ? null : ctx.partnerId()) : contexts.requireNodeInScope(ctx, branchId);
        return policies.resolve(ctx.rootId(), branch, courseId);
    }

    /** Chủ trung tâm hoặc kế toán cấp gốc. */
    private static boolean moneyAuthorized(CallerContext ctx) {
        return ctx.isOwner() || ctx.role() == com.moovpark.moovparkbackend.models.enums.StaffRole.ACCOUNTANT;
    }

    private CallerContext rootWriter(User user) {
        CallerContext ctx = contexts.resolve(user);
        if (ctx.persona() != Persona.ROOT_OWNER && ctx.persona() != Persona.ROOT_STAFF) {
            throw new ForbiddenException("Only head office can change academic policies.");
        }
        return ctx;
    }
}
