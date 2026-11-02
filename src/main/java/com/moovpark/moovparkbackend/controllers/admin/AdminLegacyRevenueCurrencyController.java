package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.LegacyRevenueCurrencyAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Read-only V114 evidence tooling; applying a review stays on the controlled SQL script. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/tenants/{rootId}/legacy-revenue-currency")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminLegacyRevenueCurrencyController {
    private final LegacyRevenueCurrencyAuditService service;

    @GetMapping
    public LegacyRevenueCurrencyAuditService.Audit audit(@PathVariable Integer rootId) {
        return service.audit(rootId);
    }

    @PostMapping
    public LegacyRevenueCurrencyAuditService.Audit apply(@PathVariable Integer rootId,
            @RequestBody LegacyRevenueCurrencyAuditService.ReviewRequest request,
            @AuthenticationPrincipal User user) {
        return service.applyReview(rootId, request, user.getId());
    }
}
