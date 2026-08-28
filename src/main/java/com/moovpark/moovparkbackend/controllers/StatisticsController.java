package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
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
    private final PartnerRepository partnerRepository;
    private final StaffRepository staffRepository;

    // ──────────────────── Helper: resolve effective rootTenantId ────────────────────

    /**
     * Resolve rootTenantId tu authenticated user, KHONG trust query param.
     *
     * <p>WHY (V20260516 — root tenant model): caller co the la:
     * <ul>
     *   <li>CENTER/COMPLEX login: JWT.partnerId = self.id = rootTenantId → OK.</li>
     *   <li>PARTNER (zone admin) login: JWT.partnerId = zone.id ≠ rootTenantId.
     *       Promote len zone.parentId de service detect isRoot=true → query
     *       qua pool (findByRootTenantId) thay vi zone scope.</li>
     *   <li>Staff (ACADEMIC/RECEPTION/SALES): staff.partnerId co the la zone.id
     *       (legacy data pre-migration) hoac rootTenantId (post-migration).
     *       Resolve qua Staff → Partner → parentId de safe ca 2 case.</li>
     * </ul></p>
     *
     * <p>WHY ignore client query param: server-authoritative resolve = 1 place;
     * fix BE = N client (web/mobile) khong can sua. Cung pattern voi
     * {@link NotificationController#resolveRootTenantId} va
     * {@link ReportController#resolveRootTenantId}.</p>
     */
    private Integer resolveRootTenantId(User user, Integer fallback) {
        if (user == null) return fallback;
        // 1. Staff path: staff thuoc root (Complex/Center), khong gan zone cu the.
        //   staff.partnerId = root tenant id → tra ve thang. Guard parentId chi de
        //   defensive cho legacy data neu co staff bi gan zone nham.
        var staffOpt = staffRepository.findByUserId(user.getId());
        if (staffOpt.isPresent()) {
            return partnerRepository.findById(staffOpt.get().getPartnerId())
                    .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                    .orElse(fallback);
        }
        // 2. Partner/Center/Complex path: KHONG promote.
        //
        // WHY (V20260516-fix): Zone admin (PARTNER co parent=Complex) login → JWT
        //   .partnerId = zone.id. Truoc day promote zone -> complex khien moi metric
        //   cua zone bi keo ve pool complex:
        //     - pendingRegistrations filter r.partner.id == complex.id → 0 (registration
        //       tao tai zone luu zone.id).
        //     - monthlyInvoices findConfirmedInRange([complex.id]) → 0 (invoice.partnerId
        //       = zone.id).
        //     - activeStudents/Teachers tra ve pool toan complex → sai scope cho zone.
        //
        //   Tin JWT.partnerId tu Partner record la dung scope; service tu detect isRoot
        //   tu partner.type (CENTER/COMPLEX vs PARTNER) de chon pool query (root) hoac
        //   scope query (zone qua enrollment/junction).
        return partnerRepository.findByUserId(user.getId())
                .map(p -> p.getId())
                .orElse(fallback);
    }

    @Operation(summary = "Student registration statistics (attendance, leave, invoices)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','RECEPTION','SALES','ACCOUNTANT')")
    @GetMapping("/students")
    public ResponseEntity<StudentStatsResult> getStudentStats(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(statisticsService.getStudentRegistrationStats(
                resolveRootTenantId(user, partnerId)));
    }

    @Operation(summary = "Teacher monthly statistics (check-in rate)")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC','RECEPTION')")
    @GetMapping("/teachers")
    public ResponseEntity<TeacherStatsResult> getTeacherStats(
            @RequestParam Integer partnerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(statisticsService.getTeacherMonthlyStats(
                resolveRootTenantId(user, partnerId), fromDate, toDate));
    }

    // ──────────────────── Partner Admin Endpoints ────────────────────

    @Operation(summary = "Partner Admin: Get dashboard KPI metrics")
    @GetMapping("/partner/dashboard-kpi")
    public ResponseEntity<PartnerDashboardData> getPartnerDashboardKpi(
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        // WHY resolve (V20260516): Staff (ACADEMIC/RECEPTION/SALES) login → JWT
        //   .partnerId co the la zone.id, khong phai rootTenantId. Khong promote
        //   se khien service detect isRoot=false → query zone scope → tra 0
        //   ngay ca khi pool root co teacher/student. Xem getPartnerDashboardKpi
        //   trong StatisticsServiceImpl.
        Integer effectiveId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(statisticsService.getPartnerDashboardKpi(effectiveId));
    }

    @Operation(summary = "Partner Admin: Get student distribution statistics")
    @GetMapping("/partner/student-distribution")
    public ResponseEntity<StudentDistributionStats> getStudentDistribution(
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer effectiveId = resolveRootTenantId(user, partnerId);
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
            @RequestParam Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterDashboard(
                resolveRootTenantId(user, centerId), fromDate, toDate));
    }

    @Operation(summary = "Center Admin: Get revenue statistics per center")
    @GetMapping("/center/revenue")
    public ResponseEntity<CenterRevenueReport> getCenterRevenue(
            @RequestParam Integer centerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal User user) {

        if (fromDate == null)
            fromDate = LocalDate.now().minusDays(30);
        if (toDate == null)
            toDate = LocalDate.now();

        return ResponseEntity.ok(statisticsService.getCenterRevenueReport(
                resolveRootTenantId(user, centerId), fromDate, toDate));
    }
}
