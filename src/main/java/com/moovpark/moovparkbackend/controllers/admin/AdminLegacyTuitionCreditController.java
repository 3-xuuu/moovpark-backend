package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.LegacyTuitionCreditService;
import com.moovpark.moovparkbackend.services.LegacyPointAllocationDisputeService;
import com.moovpark.moovparkbackend.services.LegacyPointAllocationCorrectionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Explicit operations tooling: no startup job or bulk mutation of customer balances. */
@RestController @RequiredArgsConstructor
@RequestMapping("/api/admin/tenants/{rootId}/legacy-tuition-credits")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminLegacyTuitionCreditController {
    private final LegacyTuitionCreditService service;
    private final com.moovpark.moovparkbackend.services.LegacyPointAllocationService allocationService;
    private final LegacyPointAllocationDisputeService disputeService;
    private final LegacyPointAllocationCorrectionService correctionService;
    public record Confirmation(@NotBlank @Pattern(regexp = "[a-f0-9]{64}") String quoteHash) {}

    @GetMapping
    public Page<LegacyTuitionCreditService.Review> report(@PathVariable Integer rootId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return service.report(rootId, page, size);
    }

    @GetMapping("/{topupId}")
    public LegacyTuitionCreditService.Review preview(@PathVariable Integer rootId, @PathVariable Integer topupId) {
        return service.preview(rootId, topupId);
    }

    @PostMapping("/{topupId}/migrate")
    public LegacyTuitionCreditService.Review migrate(@PathVariable Integer rootId, @PathVariable Integer topupId,
            @Valid @RequestBody Confirmation request, @AuthenticationPrincipal User user) {
        return service.migrate(rootId, topupId, request.quoteHash(), user.getId());
    }

    @GetMapping("/{topupId}/point-history")
    public LegacyTuitionCreditService.PointHistory pointHistory(@PathVariable Integer rootId,@PathVariable Integer topupId) {
        return service.pointHistory(rootId,topupId);
    }

    @PostMapping("/{topupId}/allocation-reviews")
    public com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Snapshot allocationReview(
            @PathVariable Integer rootId,@PathVariable Integer topupId,
            @Valid @RequestBody com.moovpark.moovparkbackend.services.LegacyPointAllocationService.Request request,
            @AuthenticationPrincipal User user) {
        return allocationService.review(rootId,topupId,request,user.getId());
    }

    @PostMapping("/{topupId}/allocation-disputes")
    public LegacyPointAllocationDisputeService.Dispute dispute(
            @PathVariable Integer rootId,@PathVariable Integer topupId,
            @Valid @RequestBody LegacyPointAllocationDisputeService.Request request,
            @AuthenticationPrincipal User user) {
        return disputeService.dispute(rootId,topupId,request,user.getId());
    }

    @PostMapping("/{topupId}/allocation-corrections")
    public LegacyPointAllocationCorrectionService.Correction correction(
            @PathVariable Integer rootId,@PathVariable Integer topupId,
            @Valid @RequestBody LegacyPointAllocationCorrectionService.Request request,
            @AuthenticationPrincipal User user) {
        return correctionService.correct(rootId,topupId,request,user.getId());
    }
}
