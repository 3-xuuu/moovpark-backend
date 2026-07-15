package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetSlaRequest;
import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSeries;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.SlaSetting;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.StaffDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.SeriesBucket;
import com.moovpark.moovparkbackend.services.KpiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;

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

    @Operation(summary = "[STAFF] Chuỗi doanh thu theo ngày/tuần/tháng/quý/năm — nguồn biểu đồ")
    @GetMapping("/series")
    public ResponseEntity<KpiSeries> series(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String bucket,
            @RequestParam(required = false) Integer count,
            // Giữ tương thích client cũ: chỉ truyền ?months=N → chuỗi tháng, count=months.
            @RequestParam(required = false) Integer months) {
        SeriesBucket b = SeriesBucket.parse(bucket);
        Integer n = count != null ? count : months;
        return ResponseEntity.ok(service.series(user, b, n));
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

    @Operation(summary = "[OWNER] Báo cáo tháng của cả trường — PDF")
    @GetMapping(value = "/report.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> monthlyReport(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String lang) {
        byte[] pdf = service.monthlyReportPdf(user, period, lang);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"school-report-" + safeFileLabel(period) + ".pdf\"")
                .body(pdf);
    }

    /**
     * {@code period} đi thẳng từ query string vào một response header, nên phải lọc
     * trước: chỉ giữ chữ số và dấu gạch nối. Không lọc thì một giá trị chứa xuống dòng
     * hoặc dấu nháy sẽ bẻ được header Content-Disposition.
     */
    private static String safeFileLabel(String period) {
        if (period == null || period.isBlank()) return YearMonth.now().toString();
        String cleaned = period.trim().replaceAll("[^0-9-]", "");
        return cleaned.isEmpty() ? YearMonth.now().toString() : cleaned;
    }
}
