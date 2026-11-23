package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.PulseResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.TrendResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.executive.ExecutiveDashboardService;
import com.moovpark.moovparkbackend.services.executive.ExecutiveDashboardExportService;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import com.moovpark.moovparkbackend.services.executive.BranchMatrixRow;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Executive Dashboard — Branch Matrix so sánh chi nhánh cho CEO (Center/Complex).
 * Xem docs/EXECUTIVE_DASHBOARD_PLAN.md.
 *
 * WHY tách khỏi StatisticsController (/api/statistics)?
 * -> StatisticsController đã phục vụ 3 persona (system admin / center / partner)
 *    với 3 phạm vi khác nhau — thêm module mới vào đó làm nặng thêm 1 controller
 *    vốn đã quá tải. Prefix riêng cho phép đặt @PreAuthorize 1 lần ở class-level,
 *    và Đợt E (rollup table / read-replica) sau này không phải sửa client.
 */
@RestController
@RequestMapping("/api/executive")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','SYSTEM_ADMIN')")
@Tag(name = "Executive Dashboard", description = "Branch Matrix — so sánh chi nhánh nhiều trục cho CEO")
public class ExecutiveDashboardController {

    private final ExecutiveDashboardService executiveDashboardService;
    private final ExecutiveDashboardExportService exportService;

    /**
     * WHY PARTNER (chủ chi nhánh) cũng được phép gọi, không chỉ CENTER/COMPLEX?
     * -> BRANCH_OWNER gọi vào vẫn AN TOÀN: {@code CallerContext.visiblePartnerIds()}
     *    của họ chỉ có đúng 1 phần tử (chính họ) — response tự "degrade" thành
     *    ma trận 1 dòng thay vì bị chặn hẳn (xem ExecutiveDashboardServiceImpl).
     *    Chặn PARTNER ở đây là chặn oan chủ chi nhánh xem lại chính số liệu của họ.
     */
    @Operation(summary = "Branch Matrix — doanh thu / công nợ quá hạn / sĩ số ròng theo từng chi nhánh")
    @GetMapping("/branch-matrix")
    public ResponseEntity<BranchMatrixResponse> getBranchMatrix(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false, defaultValue = "true") boolean desc,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {

        // WHY default range = 30 ngày gần nhất: mirror StatisticsController (mọi
        //   endpoint dashboard khác trong app đều mặc định 30 ngày khi client
        //   không truyền — giữ hành vi nhất quán giữa các trang).
        if (fromDate == null) fromDate = LocalDate.now().minusDays(30);
        if (toDate == null) toDate = LocalDate.now();

        return ResponseEntity.ok(executiveDashboardService.getBranchMatrix(
                user, rootId, fromDate, toDate, parseSortKey(sort), desc, currency));
    }

    @GetMapping("/branch-matrix.xlsx")
    public ResponseEntity<byte[]> exportBranchMatrixXlsx(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "true") boolean desc,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {
        return download(exportService.exportXlsx(user, rootId, fromDate, toDate, parseSortKey(sort), desc, currency),
                "MoovPark-Branch-Matrix-" + toDate + ".xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @GetMapping("/branch-matrix.pdf")
    public ResponseEntity<byte[]> exportBranchMatrixPdf(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "true") boolean desc,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {
        return download(exportService.exportPdf(user, rootId, fromDate, toDate, parseSortKey(sort), desc, currency),
                "MoovPark-Branch-Matrix-" + toDate + ".pdf", MediaType.APPLICATION_PDF_VALUE);
    }

    private ResponseEntity<byte[]> download(byte[] body, String filename, String contentType) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .contentLength(body.length)
                .body(body);
    }

    @Operation(summary = "Pulse — 5 KPI toàn chuỗi và biến động so với kỳ trước")
    @GetMapping("/overview")
    public ResponseEntity<PulseResponse> getOverview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {
        if (fromDate == null) fromDate = LocalDate.now().minusDays(30);
        if (toDate == null) toDate = LocalDate.now();
        return ResponseEntity.ok(executiveDashboardService.getOverview(user, rootId, fromDate, toDate, currency));
    }

    @Operation(summary = "Executive trend — doanh thu / sĩ số ròng / hài lòng theo chi nhánh")
    @GetMapping("/trend")
    public ResponseEntity<TrendResponse> getTrend(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "REVENUE") MetricKey metric,
            @RequestParam(defaultValue = "MONTH") String granularity,
            @RequestParam(required = false) List<Integer> branchIds,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(executiveDashboardService.getTrend(user, rootId, fromDate, toDate, metric, granularity, branchIds, currency));
    }

    @GetMapping("/branches/{id}/snapshot")
    public ResponseEntity<BranchMatrixRow> getBranchSnapshot(
            @PathVariable Integer id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer rootId,
            @RequestParam(required = false) String currency,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(executiveDashboardService.getBranchSnapshot(user, rootId, id, fromDate, toDate, currency));
    }

    /** sort không hợp lệ/rỗng → null, service tự fallback MetricKey.REVENUE. */
    private MetricKey parseSortKey(String sort) {
        if (sort == null || sort.isBlank()) return null;
        try {
            return MetricKey.valueOf(sort.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
