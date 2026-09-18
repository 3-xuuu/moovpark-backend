package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.dto.response.AiEntitlementResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ReportService;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.TemplateScopeResolver;
import com.moovpark.moovparkbackend.services.impl.ReportTemplatePdfService;
import com.moovpark.moovparkbackend.services.quota.AiCreditBalanceService;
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
    private final com.moovpark.moovparkbackend.repositories.ReportRepository reportRepository;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.TeacherRepository teacherRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final AiCreditBalanceService aiCreditBalanceService;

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
    public ResponseEntity<ReportDetail> getReport(@PathVariable Integer id,
                                                  @AuthenticationPrincipal User user) {
        assertReportReadable(user, id);
        return ResponseEntity.ok(reportService.getReport(id));
    }

    // [D] GET report mở cho parent (family-web đọc). Soạn/sửa/xoá: GV (teacher-web) + staff. KHÔNG cho PARENT.
    /**
     * Nháp nhận xét bằng Moov AI (plan AI_SERVICE §7.2). Không lưu gì — GV sửa rồi POST/PUT như
     * thường, kèm {@code aiDraftComment} để BE đo tỷ lệ sửa. Lỗi ai-service → 400 BusinessException
     * (message ngắn), form không vỡ.
     */
    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Moov AI credit availability for report drafting")
    @GetMapping("/api/reports/ai-entitlement")
    public ResponseEntity<AiEntitlementResponse> aiEntitlement(
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        var balance = aiCreditBalanceService.forRoot(rootTenantId);
        boolean available = balance.aiEnabled()
                && (balance.stale() || balance.unlimited() || (balance.remaining() != null && balance.remaining() >= 4));
        return ResponseEntity.ok(new AiEntitlementResponse(
                balance.aiEnabled(), available, balance.remaining(), balance.unlimited(), balance.stale()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Previous report's section scores for radar overlay — no AI, no credit cost")
    @GetMapping("/api/reports/previous-section-scores")
    public ResponseEntity<List<SectionScore>> previousSectionScores(
            @RequestParam Integer studentId,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.previousSectionScores(studentId, rootTenantId, resolveBranchId(user)));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] AI draft of the report comment (nothing is saved)")
    @PostMapping("/api/reports/ai-draft")
    public ResponseEntity<AiDraftResponse> aiDraft(
            @Valid @RequestBody AiDraftRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(reportService.generateAiDraft(request, rootTenantId, resolveBranchId(user)));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Create a report with optional file upload")
    @PostMapping(value = "/api/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> createReport(
            @Valid @RequestPart("data") CreateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        assertTeacherIdentity(user, request.teacherId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(request, file, rootTenantId, resolveBranchId(user)));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Update a report")
    @PutMapping(value = "/api/reports/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> updateReport(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        assertReportWritable(user, id, rootTenantId, resolveBranchId(user));
        return ResponseEntity.ok(reportService.updateReport(id, request, file, rootTenantId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Approve a report or return it to the review queue")
    @PatchMapping("/api/reports/{id}/approval")
    public ResponseEntity<ReportDetail> updateReportApproval(
            @PathVariable Integer id,
            @Valid @RequestBody ReportApprovalRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        assertReportInScope(id, rootTenantId, resolveBranchId(user));
        return ResponseEntity.ok(reportService.updateApprovalStatus(id, request, user.getId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Delete a report and its file")
    @DeleteMapping("/api/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(@PathVariable Integer id,
                             @AuthenticationPrincipal User user) {
        assertReportWritable(user, id, resolveRootTenantId(user, null), resolveBranchId(user));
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
            @RequestParam(required = false) String lang,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        assertReportReadable(user, id);
        ReportDetail detail = reportService.getReport(id);

        ReportTemplateDetail template = null;
        if (detail.reportTemplateId() != null) {
            try {
                template = templateService.getTemplateDetail(detail.reportTemplateId(), rootTenantId);
            } catch (ResourceNotFoundException ignored) {
                // Template đã xoá — render fallback từ snapshot trong results.
            }
        }
        byte[] pdf = pdfService.renderReport(detail, template, lang);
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
        var parent = parentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may view child reports."));
        boolean ownsAll = request.studentIds() != null && request.studentIds().stream().allMatch(studentId ->
                studentRepository.findById(studentId)
                        .map(student -> parent.getId().equals(student.getParentId()))
                        .orElse(false));
        if (!ownsAll) throw new ForbiddenException("Parents may only view reports for their own children.");
        Integer rootTenantId = partnerRepository.findById(parent.getPartnerId())
                .map(partner -> partner.resolveTenantRootId())
                .orElse(request.partnerId());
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
        var teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ForbiddenException("Only teachers may view teacher reports."));
        if (!teacher.getId().equals(teacherId)) {
            throw new ForbiddenException("Teachers may only view their own reports.");
        }
        return ResponseEntity.ok(reportService.getReportsByTeacher(teacher.getId(), teacher.getRootTenantId()));
    }

    /** Inline DTO — simple enough to keep co-located. */
    public record ReportsByParentRequest(List<Integer> studentIds, Integer partnerId) {}

    private void assertReportInScope(Integer reportId, Integer rootTenantId, Integer branchId) {
        var report = reportRepository.findWithDetailsById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (rootTenantId == null || !rootTenantId.equals(report.getRootTenantId())) {
            throw new ForbiddenException("Report is outside your tenant scope.");
        }
        if (branchId != null && (report.getClassEntity() == null
                || !branchId.equals(report.getClassEntity().getPartnerId()))) {
            throw new ForbiddenException("Report is outside your branch scope.");
        }
    }

    private void assertTeacherIdentity(User user, Integer requestedTeacherId) {
        if (!user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.TEACHER)) return;
        Integer ownTeacherId = teacherRepository.findByUserId(user.getId()).map(t -> t.getId()).orElse(null);
        if (ownTeacherId == null || !ownTeacherId.equals(requestedTeacherId)) {
            throw new ForbiddenException("Teachers may only create reports as themselves.");
        }
    }

    private void assertReportWritable(User user, Integer reportId, Integer rootTenantId, Integer branchId) {
        assertReportInScope(reportId, rootTenantId, branchId);
        if (!user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.TEACHER)) return;
        var report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        Integer ownTeacherId = teacherRepository.findByUserId(user.getId()).map(t -> t.getId()).orElse(null);
        if (ownTeacherId == null || !ownTeacherId.equals(report.getTeacherId())) {
            throw new ForbiddenException("Teachers may only change their own reports.");
        }
    }

    private void assertReportReadable(User user, Integer reportId) {
        var report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.PARENT)) {
            Integer parentId = parentRepository.findByUserId(user.getId()).map(p -> p.getId()).orElse(null);
            boolean ownsStudent = studentRepository.findById(report.getStudentId())
                    .map(student -> parentId != null && parentId.equals(student.getParentId())).orElse(false);
            if (!ownsStudent) throw new ForbiddenException("Parents may only view their own child's report.");
            if (!"APPROVED".equals(report.getStatus())) {
                throw new ForbiddenException("This report is still awaiting review.");
            }
            return;
        }
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.TEACHER)) {
            Integer teacherId = teacherRepository.findByUserId(user.getId()).map(t -> t.getId()).orElse(null);
            if (teacherId == null || !teacherId.equals(report.getTeacherId())) {
                throw new ForbiddenException("Teachers may only view their own reports.");
            }
            return;
        }
        assertReportInScope(reportId, resolveRootTenantId(user, null), resolveBranchId(user));
    }
}
