package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.dto.response.AiEntitlementResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ReportService;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.models.Report;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.TemplateScope;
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
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.repositories.ReportRepository reportRepository;
    private final AiCreditBalanceService aiCreditBalanceService;
    private final DelegationGuard delegationGuard;

    // ──────────────────── Helper ────────────────────

    /**
     * Phạm vi báo cáo của caller từ {@link CallerContextService#templateScope}: root/branch/
     * staff/teacher đúng như TemplateScopeResolver cũ, nhưng PARENT và SYSTEM_ADMIN → 403
     * thay vì fallback theo tham số client (ROLE-AUDIT H12 FO-3, P0-4/P0-5). Tham số
     * {@code partnerId} client gửi KHÔNG được dùng làm phạm vi ở bất kỳ endpoint nào dưới đây.
     */
    private TemplateScope scopeOf(CallerContext ctx) {
        return callerContextService.templateScope(ctx);
    }

    /**
     * @deprecated FE migrate sang {@link #pageReports} de tan dung pagination.
     *             Endpoint nay van work nhung trung tam co > 200 report se cham
     *             + ton RAM. Giu lai cho backward-compat trong sprint migration.
     */
    @Deprecated
    @Operation(summary = "[WEB][DEPRECATED] Get all reports — use /page instead")
    @GetMapping("/api/reports")
    public ResponseEntity<List<ReportSummary>> getReports(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(callerContextService.resolve(user));
        return ResponseEntity.ok(reportService.getReports(scope.rootTenantId(), scope.branchId()));
    }

    @Operation(summary = "[WEB] Paginated reports for caller's root tenant + optional search")
    @GetMapping("/api/reports/page")
    public ResponseEntity<Page<ReportSummary>> pageReports(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false, defaultValue = "") String search,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(callerContextService.resolve(user));
        return ResponseEntity.ok(reportService.pageReports(scope.rootTenantId(), scope.branchId(), search, pageable));
    }

    @Operation(summary = "[WEB] Get report details with results")
    @GetMapping("/api/reports/{id}")
    public ResponseEntity<ReportDetail> getReport(@PathVariable Integer id,
                                                  @AuthenticationPrincipal User user) {
        assertReportReadable(callerContextService.resolve(user), id);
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
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = scopeOf(callerContextService.resolve(user)).rootTenantId();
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
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) Integer periodId,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(callerContextService.resolve(user));
        return ResponseEntity.ok(reportService.previousSectionScores(
                studentId, classId, periodId, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] AI draft of the report comment (nothing is saved)")
    @PostMapping("/api/reports/ai-draft")
    public ResponseEntity<AiDraftResponse> aiDraft(
            @Valid @RequestBody AiDraftRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(callerContextService.resolve(user));
        return ResponseEntity.ok(reportService.generateAiDraft(request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Create a report with optional file upload")
    @PostMapping(value = "/api/reports", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> createReport(
            @Valid @RequestPart("data") CreateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        TemplateScope scope = scopeOf(ctx);
        assertReportsDelegated(scope);
        assertTeacherIdentity(ctx, request.teacherId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.createReport(request, file, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Update a report")
    @PutMapping(value = "/api/reports/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReportDetail> updateReport(
            @PathVariable Integer id,
            @Valid @RequestPart("data") UpdateReportRequest request,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        TemplateScope scope = scopeOf(ctx);
        assertReportsDelegated(scope);
        assertReportWritable(ctx, id, scope.rootTenantId(), scope.branchId());
        return ResponseEntity.ok(reportService.updateReport(id, request, file, scope.rootTenantId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Approve a report or return it to the review queue")
    @PatchMapping("/api/reports/{id}/approval")
    public ResponseEntity<ReportDetail> updateReportApproval(
            @PathVariable Integer id,
            @Valid @RequestBody ReportApprovalRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(callerContextService.resolve(user));
        assertReportsDelegated(scope);
        assertReportInScope(id, scope.rootTenantId(), scope.branchId());
        return ResponseEntity.ok(reportService.updateApprovalStatus(id, request, user.getId()));
    }

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Delete a report and its file")
    @DeleteMapping("/api/reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteReport(@PathVariable Integer id,
                             @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        TemplateScope scope = scopeOf(ctx);
        assertReportsDelegated(scope);
        assertReportWritable(ctx, id, scope.rootTenantId(), scope.branchId());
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
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String lang,
            @AuthenticationPrincipal User user) {
        // Kiểm quyền đọc TRƯỚC (PARENT đi qua đứa con, không qua tenant), rồi lấy root từ
        // chính report đã được phép đọc — không resolve tenant cho phụ huynh, không tin partnerId.
        Report report = assertReportReadable(callerContextService.resolve(user), id);
        Integer rootTenantId = report.getRootTenantId();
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
        CallerContext ctx = callerContextService.resolve(user);
        callerContextService.requireParent(ctx, null);
        if (request.studentIds() == null || request.studentIds().isEmpty()) {
            throw new ForbiddenException("Parents may only view reports for their own children.");
        }
        // Mỗi học viên phải là con mình (qua Student.parentId). Root lấy từ CON, không từ
        // phụ huynh (PARENT không có tenant) và không từ partnerId client.
        List<Integer> childRoots = callerContextService.requireStudents(ctx, request.studentIds()).stream()
                .map(com.moovpark.moovparkbackend.models.Student::getRootTenantId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (childRoots.isEmpty()) {
            throw new ForbiddenException("The student does not belong to any center.");
        }
        Integer rootTenantId = request.partnerId() != null && childRoots.contains(request.partnerId())
                ? request.partnerId()
                : childRoots.get(0);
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
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isTeacher()) {
            throw new ForbiddenException("Only teachers may view teacher reports.");
        }
        Integer ownId = callerContextService.requireTeacher(ctx, teacherId);
        return ResponseEntity.ok(reportService.getReportsByTeacher(ownId, ctx.rootId()));
    }

    /** Inline DTO — simple enough to keep co-located. */
    public record ReportsByParentRequest(List<Integer> studentIds, Integer partnerId) {}

    /**
     * Chi nhánh (zone PARTNER, cả owner lẫn staff — {@code TemplateScope.isBranch()}
     * chỉ true cho BRANCH_OWNER/BRANCH_STAFF, xem
     * {@link CallerContextService#templateScope}) chỉ được ghi/duyệt báo cáo nếu root
     * đã uỷ quyền {@code MANAGE_REPORTS} (ROLE-AUDIT P0-14, 22/09/2026). Root
     * (ROOT_OWNER/ROOT_STAFF) và TEACHER luôn có {@code branchId == null} →
     * {@code isBranch()} false → bỏ qua, không cần uỷ quyền gì (giáo viên soạn báo
     * cáo là nghiệp vụ chính, không phải branch delegation).
     *
     * <p>{@code DelegationGuard.assertDelegated} nay ném 403 cho MỌI capability (Đợt D,
     * 22/09/2026 — gộp {@code assertDelegatedOrForbidden} cũ vào đây), nên chỗ này
     * không còn cần gọi method riêng nữa.</p>
     */
    private void assertReportsDelegated(TemplateScope scope) {
        if (scope.isBranch()) {
            delegationGuard.assertDelegated(scope.branchId(), DelegatedCapability.MANAGE_REPORTS);
        }
    }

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

    /**
     * Giáo viên chỉ được soạn report với tư cách chính mình. Staff/owner: teacherId (nếu có)
     * phải thuộc cùng root tenant.
     */
    private void assertTeacherIdentity(CallerContext ctx, Integer requestedTeacherId) {
        if (ctx.isTeacher()) {
            if (requestedTeacherId == null || !requestedTeacherId.equals(ctx.teacherId())) {
                throw new ForbiddenException("Teachers may only create reports as themselves.");
            }
            return;
        }
        if (requestedTeacherId != null) {
            callerContextService.requireTeacher(ctx, requestedTeacherId);
        }
    }

    private void assertReportWritable(CallerContext ctx, Integer reportId, Integer rootTenantId, Integer branchId) {
        assertReportInScope(reportId, rootTenantId, branchId);
        if (!ctx.isTeacher()) return;
        var report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (!ctx.teacherId().equals(report.getTeacherId())) {
            throw new ForbiddenException("Teachers may only change their own reports.");
        }
    }

    /**
     * Ai đọc được report nào — rẽ nhánh PARENT/TEACHER TRƯỚC khi chạm tới phạm vi tenant
     * (quy tắc chung từ 21/09/2026: quyền của phụ huynh đi qua đứa con).
     *
     * @return report đã được phép đọc (caller dùng {@code getRootTenantId()} nếu cần).
     */
    private Report assertReportReadable(CallerContext ctx, Integer reportId) {
        var report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        if (ctx.isParent()) {
            callerContextService.requireStudent(ctx, report.getStudentId()); // con mình, else 403
            if (!"APPROVED".equals(report.getStatus())) {
                throw new ForbiddenException("This report is still awaiting review.");
            }
            return report;
        }
        if (ctx.isTeacher()) {
            if (!ctx.teacherId().equals(report.getTeacherId())) {
                throw new ForbiddenException("Teachers may only view their own reports.");
            }
            return report;
        }
        TemplateScope scope = scopeOf(ctx);
        assertReportInScope(reportId, scope.rootTenantId(), scope.branchId());
        return report;
    }
}
