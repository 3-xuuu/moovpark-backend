package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetSlaRequest;
import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSeries;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.SlaSetting;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.StaffDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.KpiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * KPI (school-web). Path prefix {@code /api/partner/kpi} → gated to STAFF_ROLES;
 * leaderboard / staff-detail / target / SLA là owner-only trong service.
 * {@code period} = yyyy-MM (mặc định tháng hiện tại).
 */
@RestController
@RequestMapping("/api/partner/kpi")
@RequiredArgsConstructor
@Tag(name = "KPI", description = "KPI staff — convert, doanh thu, phản hồi, SLA, target")
public class KpiController {

    private final KpiService service;

    @Operation(summary = "[STAFF] KPI của tôi (staff: của mình; chủ trường: cả phòng)")
    @GetMapping("/me")
    public ResponseEntity<KpiSummary> me(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String period) {
        return ResponseEntity.ok(service.myKpi(user, period));
    }

    @Operation(summary = "[OWNER] Bảng xếp hạng theo role (rỗng → SALES); chủ trung tâm lọc được theo chi nhánh")
    @GetMapping("/leaderboard")
    public ResponseEntity<Leaderboard> leaderboard(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) Integer branchId,
            @RequestParam(required = false) String role) {
        return ResponseEntity.ok(service.leaderboard(user, period, branchId, role));
    }

    @Operation(summary = "[OWNER] Chi tiết một staff: KPI + lead phụ trách + việc gần đây")
    @GetMapping("/staff/{staffId}")
    public ResponseEntity<StaffDetail> staffDetail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer staffId,
            @RequestParam(required = false) String period) {
        return ResponseEntity.ok(service.staffDetail(user, staffId, period));
    }

    @Operation(summary = "[STAFF] Chuỗi KPI N tháng gần nhất — nguồn biểu đồ doanh thu")
    @GetMapping("/series")
    public ResponseEntity<KpiSeries> series(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "6") int months) {
        return ResponseEntity.ok(service.series(user, months));
    }

    @Operation(summary = "[OWNER] Đặt / cập nhật chỉ tiêu tháng")
    @PostMapping("/targets")
    public ResponseEntity<Void> setTarget(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SetTargetRequest request) {
        service.setTarget(user, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "[STAFF] Ngưỡng phản hồi (SLA) đang áp dụng")
    @GetMapping("/sla")
    public ResponseEntity<SlaSetting> getSla(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.getSla(user));
    }

    @Operation(summary = "[ROOT OWNER] Đặt ngưỡng phản hồi cho cả trường")
    @PutMapping("/sla")
    public ResponseEntity<SlaSetting> setSla(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SetSlaRequest request) {
        return ResponseEntity.ok(service.setSla(user, request));
    }
}
