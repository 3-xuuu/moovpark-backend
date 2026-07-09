package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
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
 * Sales KPI (school-web Phase 3). Path prefix {@code /api/partner/kpi} → gated
 * to STAFF_ROLES; leaderboard/target-setting are owner-only in the service.
 * {@code period} = yyyy-MM (mặc định tháng hiện tại).
 */
@RestController
@RequestMapping("/api/partner/kpi")
@RequiredArgsConstructor
@Tag(name = "KPI", description = "KPI sale — convert, doanh thu, phản hồi, target")
public class KpiController {

    private final KpiService service;

    @Operation(summary = "[STAFF] KPI của tôi (SALES: của mình; chủ trường: cả phòng)")
    @GetMapping("/me")
    public ResponseEntity<KpiSummary> me(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String period) {
        return ResponseEntity.ok(service.myKpi(user, period));
    }

    @Operation(summary = "[OWNER] Bảng xếp hạng SALES trong phòng")
    @GetMapping("/leaderboard")
    public ResponseEntity<Leaderboard> leaderboard(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String period) {
        return ResponseEntity.ok(service.leaderboard(user, period));
    }

    @Operation(summary = "[OWNER] Đặt / cập nhật chỉ tiêu tháng")
    @PostMapping("/targets")
    public ResponseEntity<Void> setTarget(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SetTargetRequest request) {
        service.setTarget(user, request);
        return ResponseEntity.ok().build();
    }
}
