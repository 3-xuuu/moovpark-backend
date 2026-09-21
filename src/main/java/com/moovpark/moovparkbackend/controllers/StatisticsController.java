package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
@Tag(name = "Statistics", description = "Student & Teacher Statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;
    private final CallerContextService callerContextService;

    // ──────────────────── Helper: resolve effective rootTenantId ────────────────────

    /**
     * Node thống kê của caller — từ {@link CallerContextService}, KHÔNG từ query param
     * (ROLE-AUDIT H11-R3, P1-3). Root (CENTER/COMPLEX + staff cấp root) → rootId, service
     * detect isRoot từ partner.type và query pool; chi nhánh (zone owner + staff chi nhánh)
     * → zone.id, chỉ số liệu của zone. Trước đây staff chi nhánh bị nâng lên root và thấy
     * số liệu toàn chuỗi.
     */
    private Integer scopeNodeOf(User user) {
        return callerContextService.resolve(user).partnerId();
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','RECEPTION','SALES','ACCOUNTANT')")
    @GetMapping("/students")
    public ResponseEntity<StudentStatsResult> getStudentStats(
            @RequestParam(required = false) Integer partnerId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(statisticsService.getStudentRegistrationStats(
                scopeNodeOf(user)));
    }

    @Operation(summary = "Teacher monthly statistics (check-in rate)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','RECEPTION')")
    @GetMapping("/teachers")
    public ResponseEntity<TeacherStatsResult> getTeacherStats(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(statisticsService.getTeacherMonthlyStats(
                scopeNodeOf(user), fromDate, toDate));
    }

    // ──────────────────── Partner Admin Endpoints ────────────────────

    @Operation(summary = "Partner Admin: Get dashboard KPI metrics")
    @GetMapping("/partner/dashboard-kpi")
    public ResponseEntity<PartnerDashboardData> getPartnerDashboardKpi(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        // WHY resolve (V20260516): Staff (ACADEMIC/RECEPTION/SALES) login → JWT
        //   .partnerId co the la zone.id, khong phai rootTenantId. Khong promote
        //   se khien service detect isRoot=false → query zone scope → tra 0
        //   ngay ca khi pool root co teacher/student. Xem getPartnerDashboardKpi
        //   trong StatisticsServiceImpl.
        Integer effectiveId = scopeNodeOf(user);
        return ResponseEntity.ok(statisticsService.getPartnerDashboardKpi(effectiveId));
    }

    @Operation(summary = "Partner Admin: Get student distribution statistics")
    @GetMapping("/partner/student-distribution")
    public ResponseEntity<StudentDistributionStats> getStudentDistribution(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer effectiveId = scopeNodeOf(user);
        return ResponseEntity.ok(statisticsService.getStudentDistribution(effectiveId));
    }

    // ──────────────────── System Admin Endpoints ────────────────────

    @Operation(summary = "System Admin: Get system-wide overview statistics")
    @GetMapping("/admin/overview")
    public ResponseEntity<SystemOverviewStats> getSystemOverviewStats() {
        return ResponseEntity.ok(statisticsService.getSystemOverviewStats());
    }

    @Operation(summary = "System Admin: Enhanced dashboard with chart data (filtered by date range)")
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
    @GetMapping("/center/dashboard")
    public ResponseEntity<CenterDashboardResponse> getCenterDashboard(
            @RequestParam(required = false) Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterDashboard(
                scopeNodeOf(user), fromDate, toDate));
    }

    @Operation(summary = "Center Admin: Get revenue statistics per center")
    @GetMapping("/center/revenue")
    public ResponseEntity<CenterRevenueReport> getCenterRevenue(
            @RequestParam(required = false) Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterRevenueReport(
                scopeNodeOf(user), fromDate, toDate));
    }
}
