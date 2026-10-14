package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.RenewalOfferRequests.*;
import com.moovpark.moovparkbackend.dto.request.RenewalPlanRequests.AutoOfferRequest;
import com.moovpark.moovparkbackend.dto.request.RenewalPlanRequests.OutcomeRequest;
import com.moovpark.moovparkbackend.dto.response.RenewalOfferResponses.*;
import com.moovpark.moovparkbackend.dto.response.RenewalPlanResponses.BoardRow;
import com.moovpark.moovparkbackend.dto.response.RenewalPlanResponses.StudentSuggestion;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.dto.response.RenewalKpiResponses.KpiReport;
import com.moovpark.moovparkbackend.services.RenewalKpiService;
import com.moovpark.moovparkbackend.services.RenewalOfferService;
import com.moovpark.moovparkbackend.services.RenewalPlanningService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Đề nghị tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5). Phía nhân viên dùng chung nhóm route bảo lưu / chuyển lớp
 * ({@code /api/partner/enrollments/**}); phía phụ huynh ở {@code /api/app/renewal-offers}.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Renewal offers", description = "Re-enrolment offers that hold a seat for a returning student")
public class RenewalOfferController {

    private final RenewalOfferService offerService;
    private final RenewalPlanningService planningService;
    private final RenewalKpiService kpiService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final AppIdentityGuard identityGuard;

    // ───────────── nhân viên ─────────────

    @Operation(summary = "Offer students a seat in a next class; each offer holds a seat for the priority-hold period")
    @PostMapping("/api/partner/enrollments/renewals/offers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public CreateResult create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return offerService.create(request.offers(), ctx.rootId(), branchOf(ctx), user.getId());
    }

    @Operation(summary = "Offers of the school, or of one class when fromClassId is given")
    @GetMapping("/api/partner/enrollments/renewals/offers")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<OfferDto> list(@RequestParam(required = false) Integer fromClassId, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return offerService.list(ctx.rootId(), branchOf(ctx), fromClassId);
    }

    @Operation(summary = "Withdraw an open offer and release its seat")
    @PostMapping("/api/partner/enrollments/renewals/offers/{id}/withdraw")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public OfferDto withdraw(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return offerService.withdraw(id, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Suggested next classes for every active student of a class (next course on the path, or a retake)")
    @GetMapping("/api/partner/enrollments/renewals/suggestions")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<StudentSuggestion> suggestions(@RequestParam Integer classId, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return planningService.suggestions(classId, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Offer every student of a class the first suggested class that still has a seat")
    @PostMapping("/api/partner/enrollments/renewals/offers/auto")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public CreateResult autoOffer(@Valid @RequestBody AutoOfferRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return planningService.autoOffer(request.classId(), request.note(), ctx.rootId(), branchOf(ctx), user.getId());
    }

    @Operation(summary = "Renewal board of a class: offer, end-of-course survey answer and the outcome staff recorded per student")
    @GetMapping("/api/partner/enrollments/renewals/board")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public List<BoardRow> board(@RequestParam Integer classId, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return planningService.board(classId, ctx.rootId(), branchOf(ctx));
    }

    @Operation(summary = "Completion and renewal rates of cohort classes that ended in the range, grouped by class, teacher or branch")
    @GetMapping("/api/partner/enrollments/renewals/kpi")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public KpiReport kpi(@RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
                         @RequestParam @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to,
                         @RequestParam(required = false) String groupBy, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return kpiService.report(ctx.rootId(), branchOf(ctx), from, to, groupBy);
    }

    @Operation(summary = "Record the renewal outcome of a student (continuing / considering / not continuing) with a reason")
    @PutMapping("/api/partner/enrollments/renewals/outcomes")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    public BoardRow setOutcome(@Valid @RequestBody OutcomeRequest request, @AuthenticationPrincipal User user) {
        CallerContext ctx = scoped(user);
        return planningService.setOutcome(request, ctx.rootId(), branchOf(ctx), user.getId());
    }

    // ───────────── phụ huynh ─────────────

    @Operation(summary = "Open renewal offers for the parent's children")
    @GetMapping("/api/app/renewal-offers")
    @PreAuthorize("hasRole('PARENT')")
    public List<OfferDto> mine(@AuthenticationPrincipal User user) {
        return offerService.openForParent(identityGuard.requireParent(user, null).getId());
    }

    @Operation(summary = "Accept an offer: registers the child for the class (terms consent required) and approves it")
    @PostMapping("/api/app/renewal-offers/{id}/accept")
    @PreAuthorize("hasRole('PARENT')")
    public OfferDto accept(@PathVariable Integer id, @RequestBody AcceptRequest request, @AuthenticationPrincipal User user) {
        return offerService.accept(id, identityGuard.requireParent(user, null).getId(), request);
    }

    @Operation(summary = "Decline an offer and release the held seat")
    @PostMapping("/api/app/renewal-offers/{id}/decline")
    @PreAuthorize("hasRole('PARENT')")
    public OfferDto decline(@PathVariable Integer id, @RequestBody(required = false) DeclineRequest request,
                            @AuthenticationPrincipal User user) {
        return offerService.decline(id, identityGuard.requireParent(user, null).getId(), request == null ? null : request.reason());
    }

    private CallerContext scoped(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (branchOf(ctx) != null) delegationGuard.assertDelegated(branchOf(ctx), DelegatedCapability.MANAGE_STUDENTS);
        return ctx;
    }

    private Integer branchOf(CallerContext ctx) {
        return ctx.isRootNode() ? null : ctx.partnerId();
    }
}
