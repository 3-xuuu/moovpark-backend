package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.MonthlySummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.SatisfactionInsightService;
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
import org.springframework.web.bind.annotation.PostMapping;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/satisfaction-insights")
@RequiredArgsConstructor
@Tag(name = "Satisfaction Insights", description = "Deterministic readiness before AI classification")
public class SatisfactionInsightController {

    private final SatisfactionInsightService satisfactionInsightService;
    private final CallerContextService callerContextService;

    @GetMapping("/readiness")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Count review evidence available for satisfaction analysis")
    public ResponseEntity<Readiness> readiness(
            @RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(satisfactionInsightService.readiness(
                caller.rootId(), caller.branchId(), branchId, from, to));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<Dashboard> dashboard(@RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(satisfactionInsightService.dashboard(caller.rootId(), caller.branchId(), branchId, from, to));
    }

    @GetMapping("/course-surveys")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Course-end survey response rate, ratings and continue intent")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.CourseSurveyStats> courseSurveys(
            @RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(satisfactionInsightService.courseSurveyStats(caller.rootId(), caller.branchId(), branchId, from, to));
    }

    @PostMapping("/monthly-summary")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<MonthlySummary> monthlySummary(@RequestParam LocalDate month,
            @RequestParam(required = false) Integer branchId, @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        return ResponseEntity.ok(satisfactionInsightService.generateMonthlySummary(
                caller.rootId(), caller.branchId(), branchId, month));
    }
}
