package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.services.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * ReportController — Student report management (web CRUD + mobile read-only).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY endpoint {@code /api/app/reports/by-parent} dùng POST:
 * Mobile gửi list {@code studentIds} có thể dài → body JSON an toàn hơn query param.</p>
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Student Report Management — [APP] mobile, [WEB] web portal")
public class ReportController {

    private final ReportService reportService;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Get all reports for a partner")
    @GetMapping("/api/reports")
    public ResponseEntity<List<ReportSummary>> getReports(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(reportService.getReports(partnerId));
    }

    @Operation(summary = "[WEB] Get report details with results")
    @GetMapping("/api/reports/{id}")
    public ResponseEntity<ReportDetail> getReport(@PathVariable Integer id) {
        return ResponseEntity.ok(reportService.getReport(id));
    }

    @Operation(summary = "[WEB] Create a report with optional file upload")
    @PostMapping(value = "/api/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> createReport(
            @Valid @RequestPart("data") CreateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(request, file, partnerId));
    }

    @Operation(summary = "[WEB] Update a report")
    @PutMapping(value = "/api/reports/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> updateReport(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(reportService.updateReport(id, request, file, partnerId));
    }

    @Operation(summary = "[WEB] Delete a report and its file")
    @DeleteMapping("/api/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(@PathVariable Integer id) {
        reportService.deleteReport(id);
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Lấy report của các con. Thay thế endpoint .NET cũ
     * {@code /api/Kidsmoov/getReports/ByParent}.
     */
    @Operation(summary = "[APP] Get reports by student IDs (for Parent)")
    @PostMapping("/api/app/reports/by-parent")
    public ResponseEntity<List<ReportSummary>> getAppReportsByParent(
            @RequestBody ReportsByParentRequest request) {
        return ResponseEntity.ok(reportService.getReportsByStudents(
                request.studentIds(), request.partnerId()));
    }

    /**
     * [APP - Teacher] Lấy report do giáo viên tạo trong 1 partner.
     */
    @Operation(summary = "[APP] Get reports by teacher within a partner")
    @GetMapping("/api/app/reports/by-teacher")
    public ResponseEntity<List<ReportSummary>> getAppReportsByTeacher(
            @RequestParam Integer teacherId,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(reportService.getReportsByTeacher(teacherId, partnerId));
    }

    /** Inline DTO — simple enough to keep co-located. */
    public record ReportsByParentRequest(List<Integer> studentIds, Integer partnerId) {}
}
