package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ChurnRiskResponses.Dashboard;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ChurnRiskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/churn-risks")
@RequiredArgsConstructor
@Tag(name = "Churn Risks", description = "Deterministic early-warning evidence; no AI or credit cost")
public class ChurnRiskController {

    private final ChurnRiskService churnRiskService;
    private final CallerContextService callerContextService;

    @GetMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] List students needing attention using deterministic rules")
    public ResponseEntity<Dashboard> list(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        LocalDate effectiveDate = asOf == null ? LocalDate.now() : asOf;
        return ResponseEntity.ok(churnRiskService.assess(
                caller.rootId(), caller.branchId(), caller.visiblePartnerIds(), effectiveDate));
    }
}
