package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.*;
import com.moovpark.moovparkbackend.services.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
@Tag(name = "Statistics", description = "Student & Teacher Statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(summary = "Student registration statistics (attendance, leave, invoices)")
    @GetMapping("/students")
    public ResponseEntity<StudentStatsResult> getStudentStats(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(statisticsService.getStudentRegistrationStats(partnerId));
    }

    @Operation(summary = "Teacher monthly statistics (check-in rate)")
    @GetMapping("/teachers")
    public ResponseEntity<TeacherStatsResult> getTeacherStats(
            @RequestParam Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(statisticsService.getTeacherMonthlyStats(partnerId, fromDate, toDate));
    }

    // ──────────────────── Partner Admin Endpoints ────────────────────

    @Operation(summary = "Partner Admin: Get dashboard KPI metrics")
    @PreAuthorize("hasRole('PARTNER')")
    @GetMapping("/partner/dashboard-kpi")
    public ResponseEntity<PartnerDashboardData> getPartnerDashboardKpi(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(statisticsService.getPartnerDashboardKpi(partnerId));
    }

    @Operation(summary = "Partner Admin: Get student distribution statistics")
    @PreAuthorize("hasRole('PARTNER')")
    @GetMapping("/partner/student-distribution")
    public ResponseEntity<StudentDistributionStats> getStudentDistribution(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(statisticsService.getStudentDistribution(partnerId));
    }

    // ──────────────────── System Admin Endpoints ────────────────────

    @Operation(summary = "System Admin: Get system-wide overview statistics")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping("/admin/overview")
    public ResponseEntity<SystemOverviewStats> getSystemOverviewStats() {
        return ResponseEntity.ok(statisticsService.getSystemOverviewStats());
    }

    @Operation(summary = "System Admin: Enhanced dashboard with chart data (filtered by date range)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping("/admin/dashboard")
    public ResponseEntity<AdminDashboardResponse> getAdminDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        // WHY: Default range = 30 ngày gần nhất nếu client không truyền params
        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getAdminDashboard(fromDate, toDate));
    }

    // ──────────────────── Center Admin Endpoints ────────────────────

    @Operation(summary = "Center Admin: Enhanced dashboard for Center")
    @PreAuthorize("hasAnyRole('CENTER', 'PARTNER')")
    @GetMapping("/center/dashboard")
    public ResponseEntity<CenterDashboardResponse> getCenterDashboard(
            @RequestParam Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterDashboard(centerId, fromDate, toDate));
    }

    @Operation(summary = "Center Admin: Get revenue statistics per center")
    @PreAuthorize("hasAnyRole('CENTER', 'PARTNER')")
    @GetMapping("/center/revenue")
    public ResponseEntity<CenterRevenueReport> getCenterRevenue(
            @RequestParam Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterRevenueReport(centerId, fromDate, toDate));
    }
}
