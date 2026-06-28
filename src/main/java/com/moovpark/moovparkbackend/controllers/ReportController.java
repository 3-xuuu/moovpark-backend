package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ReportService;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.TemplateScopeResolver;
import com.moovpark.moovparkbackend.services.impl.ReportTemplatePdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * ReportController — Student report management.
 *
 * <p><b>V20260516 refactor:</b> Report anchor o root tenant (Complex/Center).
 * Controller resolve rootTenantId tu JWT user (xem {@link #resolveRootTenantId})
 * de tat ca caller (Center/Complex/Partner zone admin/Teacher mobile) deu
 * thay cung scope, khong phu thuoc client gui param dung hay sai.</p>
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Student Report Management — root tenant scoped (V20260516)")
public class ReportController {

    private final ReportService reportService;
    private final ReportTemplateService templateService;
    private final ReportTemplatePdfService pdfService;
    private final TemplateScopeResolver scopeResolver;

    // ──────────────────── Helper ────────────────────

    /**
     * Resolve effective rootTenantId tu authenticated user. Xem giai thich
     * dong nhu trong {@link ReportTemplateController#resolveRootTenantId}.
     */
    // Delegate sang TemplateScopeResolver (staff-aware): xử lý đúng cả PARTNER,
    //   STAFF ở root, STAFF ở chi nhánh (ACADEMIC zone) và teacher. Xem giải thích
    //   trong TemplateScopeResolver.
    private Integer resolveRootTenantId(User user, Integer fallback) {
        return scopeResolver.resolve(user, fallback).rootTenantId();
    }

    /** Zone id để CÔ LẬP report theo chi nhánh (null = root/teacher → toàn pool). */
    private Integer resolveBranchId(User user) {
        return scopeResolver.resolve(user, null).branchId();
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * @deprecated FE migrate sang {@link #pageReports} de tan dung pagination.
     *             Endpoint nay van work nhung trung tam co > 200 report se cham
     *             + ton RAM. Giu lai cho backward-compat trong sprint migration.
     */
    @Deprecated
    @Operation(summary = "[WEB][DEPRECATED] Get all reports — use /page instead")
    @GetMapping("/api/reports")
    public ResponseEntity<List<ReportSummary>> getReports(
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.getReports(rootTenantId, resolveBranchId(user)));
    }

    @Operation(summary = "[WEB] Paginated reports for caller's root tenant + optional search")
    @GetMapping("/api/reports/page")
    public ResponseEntity<Page<ReportSummary>> pageReports(
            @RequestParam Integer partnerId,
            @RequestParam(required = false, defaultValue = "") String search,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.pageReports(rootTenantId, resolveBranchId(user), search, pageable));
    }

    @Operation(summary = "[WEB] Get report details with results")
    @GetMapping("/api/reports/{id}")
    public ResponseEntity<ReportDetail> getReport(@PathVariable Integer id) {
        return ResponseEntity.ok(reportService.getReport(id));
    }

    // [D] GET report mở cho parent (family-web đọc). Soạn/sửa/xoá: GV (teacher-web) + staff. KHÔNG cho PARENT.
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "[WEB] Create a report with optional file upload")
    @PostMapping(value = "/api/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> createReport(
            @Valid @RequestPart("data") CreateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(request, file, rootTenantId, resolveBranchId(user)));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "[WEB] Update a report")
    @PutMapping(value = "/api/reports/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> updateReport(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.updateReport(id, request, file, rootTenantId));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "[WEB] Delete a report and its file")
    @DeleteMapping("/api/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(@PathVariable Integer id) {
        reportService.deleteReport(id);
    }

    /**
     * [WEB] Render report ĐÃ ĐIỀN của học viên ra PDF (Phase 2). Lấy template
     * structure (nếu report có reportTemplateId) để nhóm tiêu chí; template đã
     * xoá → fallback render flat results.
     */
    @Operation(summary = "[WEB] Render a filled student report as PDF")
    @GetMapping("/api/reports/{id}/report.pdf")
    public ResponseEntity<byte[]> reportPdf(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        ReportDetail detail = reportService.getReport(id);

        ReportTemplateDetail template = null;
        if (detail.reportTemplateId() != null) {
            try {
                template = templateService.getTemplateDetail(detail.reportTemplateId(), rootTenantId);
            } catch (ResourceNotFoundException ignored) {
                // Template đã xoá — render fallback từ snapshot trong results.
            }
        }
        byte[] pdf = pdfService.renderReport(detail, template);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"report-" + id + ".pdf\"")
                .body(pdf);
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
            @RequestBody ReportsByParentRequest request,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, request.partnerId());
        return ResponseEntity.ok(reportService.getReportsByStudents(
                request.studentIds(), rootTenantId));
    }

    /**
     * [APP - Teacher] Lấy report do giáo viên tạo trong root tenant của ho.
     */
    @Operation(summary = "[APP] Get reports by teacher within root tenant")
    @GetMapping("/api/app/reports/by-teacher")
    public ResponseEntity<List<ReportSummary>> getAppReportsByTeacher(
            @RequestParam Integer teacherId,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.getReportsByTeacher(teacherId, rootTenantId));
    }

    /** Inline DTO — simple enough to keep co-located. */
    public record ReportsByParentRequest(List<Integer> studentIds, Integer partnerId) {}
}
