package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContext.Persona;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PeriodReportGridService;
import com.moovpark.moovparkbackend.services.PeriodReportService;
import com.moovpark.moovparkbackend.services.PeriodReportService.ReportActor;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.TemplateScope;
import com.moovpark.moovparkbackend.services.impl.ReportTemplatePdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Phiếu kỳ — học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H1). Mỗi chuyển trạng thái là một endpoint riêng với luật quyền riêng
 * (thay cho {@code PATCH /api/reports/{id}/approval} chỉ có hai trạng thái của phiếu cũ).
 *
 * <p>Phiếu theo BUỔI học vẫn ở {@code /api/reports}; đây chỉ là phiếu tổng kết theo kỳ.</p>
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Period reports", description = "Report cards per academic period: draft, submit, review, release")
public class PeriodReportController {

    private static final String AUTHORS = "hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')";
    private static final String REVIEWERS = "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";

    private final PeriodReportService reportService;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;
    private final ReportTemplateService templateService;
    private final ReportTemplatePdfService pdfService;
    private final PeriodReportGridService gridService;
    private final com.moovpark.moovparkbackend.services.ReportLayoutService layoutService;
    private final com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService layoutPdfService;
    private final com.moovpark.moovparkbackend.services.ReportInsightsService insightsService;

    // ─── Soạn ───

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Create a draft report card for one student in one period")
    @PostMapping("/api/period-reports")
    public ResponseEntity<PeriodReportDetail> create(@Valid @RequestBody CreatePeriodReportRequest request,
                                                     @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        ReportActor actor = actorOf(user);
        // Nhân sự chọn giáo viên của phiếu: giáo viên đó phải cùng trung tâm. Giáo viên đăng nhập luôn là chính mình.
        if (!ctx.isTeacher() && request.teacherId() != null) {
            callerContextService.requireTeacher(ctx, request.teacherId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(reportService.create(request, actor));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Edit a draft or returned report card")
    @PutMapping("/api/period-reports/{id}")
    public PeriodReportDetail update(@PathVariable Integer id, @Valid @RequestBody UpdatePeriodReportRequest request,
                                     @AuthenticationPrincipal User user) {
        return reportService.update(id, request, actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Submit a draft or returned report card for review")
    @PostMapping("/api/period-reports/{id}/submit")
    public PeriodReportDetail submit(@PathVariable Integer id, @RequestBody(required = false) SignRequest body,
                                     @AuthenticationPrincipal User user) {
        return reportService.submit(id, actorOf(user), body == null ? null : body.signature());
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Delete a report card that was never approved")
    @DeleteMapping("/api/period-reports/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        reportService.delete(id, actorOf(user));
    }

    // ─── Duyệt ───

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Approve the current review step")
    @PostMapping("/api/period-reports/{id}/approve")
    public PeriodReportDetail approve(@PathVariable Integer id, @RequestBody(required = false) SignRequest body,
                                      @AuthenticationPrincipal User user) {
        return reportService.approve(id, actorOf(user), body == null ? null : body.signature());
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Return a submitted report card to the teacher with a reason")
    @PostMapping("/api/period-reports/{id}/return")
    public PeriodReportDetail returnReport(@PathVariable Integer id, @Valid @RequestBody ReasonRequest request,
                                           @AuthenticationPrincipal User user) {
        return reportService.returnReport(id, request.reason(), actorOf(user));
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Reopen an approved report card for correction; the released copy stays visible")
    @PostMapping("/api/period-reports/{id}/reopen")
    public PeriodReportDetail reopen(@PathVariable Integer id, @Valid @RequestBody ReasonRequest request,
                                     @AuthenticationPrincipal User user) {
        return reportService.reopen(id, request.reason(), actorOf(user));
    }

    // ─── Đọc ───

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Report cards of a period, optionally of one class")
    @GetMapping("/api/period-reports")
    public List<PeriodReportSummary> list(@RequestParam Integer periodId,
                                          @RequestParam(required = false) Integer classId,
                                          @AuthenticationPrincipal User user) {
        return reportService.listByPeriod(periodId, classId, actorOf(user));
    }

    @PreAuthorize("hasRole('TEACHER')")
    @Operation(summary = "[WEB] The signed-in teacher's own report cards")
    @GetMapping("/api/period-reports/grading-scopes")
    public List<GradingScopeInfo> gradingScopes(@AuthenticationPrincipal User user) {
        return reportService.gradingScopes(actorOf(user));
    }

    @GetMapping("/api/period-reports/mine")
    public List<PeriodReportSummary> mine(@AuthenticationPrincipal User user) {
        return reportService.listByTeacher(actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] One report card with its working content")
    @GetMapping("/api/period-reports/{id}")
    public PeriodReportDetail get(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return reportService.get(id, actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Revision history of a report card")
    @GetMapping("/api/period-reports/{id}/revisions")
    public List<RevisionResponse> revisions(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return reportService.revisions(id, actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Render the working content of a report card as PDF")
    @GetMapping("/api/period-reports/{id}/report.pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Integer id, @RequestParam(required = false) String lang,
                                      @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return pdfResponse(id, renderWorking(id, actorOf(user), ctx.rootId(), lang));
    }

    // ─── Hàng loạt ───

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Create draft report cards for every active student of a class in a period")
    @PostMapping("/api/academic-periods/{periodId}/classes/{classId}/report-drafts")
    public DraftsResult createDrafts(@PathVariable Integer periodId, @PathVariable Integer classId,
                                     @AuthenticationPrincipal User user) {
        return reportService.createDrafts(periodId, classId, actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Grading grid of a whole class in a period: the locked framework and every student's scores")
    @GetMapping("/api/academic-periods/{periodId}/classes/{classId}/report-grid")
    public ReportGrid grid(@PathVariable Integer periodId, @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        return reportService.grid(periodId, classId, actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Save the scores of many students at once; a bad row does not block the others")
    @PutMapping("/api/academic-periods/{periodId}/classes/{classId}/report-grid")
    public GridResult saveGrid(@PathVariable Integer periodId, @PathVariable Integer classId,
                               @Valid @RequestBody GridSaveRequest request, @AuthenticationPrincipal User user) {
        return gridService.save(periodId, classId, request.rows(), actorOf(user));
    }

    @PreAuthorize(AUTHORS)
    @Operation(summary = "[WEB] Submit the editable report cards of a class; incomplete ones are rejected one by one")
    @PostMapping("/api/academic-periods/{periodId}/classes/{classId}/report-grid/submit")
    public GridResult submitGrid(@PathVariable Integer periodId, @PathVariable Integer classId,
                                 @RequestBody(required = false) GridSubmitRequest request, @AuthenticationPrincipal User user) {
        return gridService.submit(periodId, classId, request == null ? null : request.studentIds(), actorOf(user),
                request == null ? null : request.signature());
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Progress of report cards per class in a period")
    @GetMapping("/api/academic-periods/{periodId}/report-progress")
    public List<ProgressClass> progress(@PathVariable Integer periodId, @AuthenticationPrincipal User user) {
        return reportService.progress(periodId, actorOf(user));
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Compare classes, teachers or branches in a period by released report cards (average result, promotion rate)")
    @GetMapping("/api/academic-periods/{periodId}/report-compare")
    public List<com.moovpark.moovparkbackend.services.ReportInsightsService.CompareRow> compare(
            @PathVariable Integer periodId, @RequestParam(defaultValue = "class") String groupBy, @AuthenticationPrincipal User user) {
        ReportActor actor = actorOf(user);
        return insightsService.compare(periodId, groupBy, actor.rootTenantId(), actor.branchId());
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] ZIP of the PDFs of every approved report card of a class in a period")
    @GetMapping("/api/academic-periods/{periodId}/classes/{classId}/report-cards.zip")
    public ResponseEntity<byte[]> classPdfs(@PathVariable Integer periodId, @PathVariable Integer classId,
                                            @RequestParam(required = false) String lang,
                                            @RequestParam(defaultValue = "false") boolean includeUnapproved,
                                            @AuthenticationPrincipal User user) throws java.io.IOException {
        ReportActor actor = actorOf(user);
        CallerContext ctx = callerContextService.resolve(user);
        var out = new java.io.ByteArrayOutputStream();
        try (var zip = new java.util.zip.ZipOutputStream(out)) {
            for (PeriodReportSummary summary : reportService.listByPeriod(periodId, classId, actor)) {
                if (!includeUnapproved && summary.status() != com.moovpark.moovparkbackend.models.enums.ReportStatus.APPROVED) continue;
                byte[] pdf = renderWorking(summary.id(), actor, ctx.rootId(), lang);
                String name = (summary.studentName() == null ? "student" : summary.studentName().replaceAll("[^\\p{L}\\p{N}._-]+", "_"))
                        + "-" + summary.id() + ".pdf";
                zip.putNextEntry(new java.util.zip.ZipEntry(name));
                zip.write(pdf);
                zip.closeEntry();
            }
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-cards-" + classId + ".zip\"")
                .body(out.toByteArray());
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] One merged PDF containing every approved report card of a class in a period")
    @GetMapping("/api/academic-periods/{periodId}/classes/{classId}/report-cards.pdf")
    public ResponseEntity<byte[]> mergedClassPdfs(@PathVariable Integer periodId, @PathVariable Integer classId,
                                                   @RequestParam(required = false) String lang,
                                                   @RequestParam(defaultValue = "false") boolean includeUnapproved,
                                                   @AuthenticationPrincipal User user) throws java.io.IOException {
        ReportActor actor = actorOf(user);
        CallerContext ctx = callerContextService.resolve(user);
        var merger = new org.apache.pdfbox.multipdf.PDFMergerUtility();
        var out = new java.io.ByteArrayOutputStream();
        int count = 0;
        for (PeriodReportSummary summary : reportService.listByPeriod(periodId, classId, actor)) {
            if (!includeUnapproved && summary.status() != com.moovpark.moovparkbackend.models.enums.ReportStatus.APPROVED) continue;
            merger.addSource(new java.io.ByteArrayInputStream(renderWorking(summary.id(), actor, ctx.rootId(), lang)));
            count++;
        }
        if (count == 0) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                    "NO_REPORTS_TO_EXPORT", includeUnapproved
                            ? "There are no report cards to merge."
                            : "There are no approved report cards to merge.");
        }
        merger.setDestinationStream(out);
        merger.mergeDocuments(org.apache.pdfbox.io.MemoryUsageSetting.setupMainMemoryOnly());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-cards-" + classId + ".pdf\"")
                .body(out.toByteArray());
    }

    @PreAuthorize(REVIEWERS)
    @Operation(summary = "[WEB] Release every approved report card of a period (manual release mode)")
    @PostMapping("/api/academic-periods/{periodId}/release")
    public ReleaseResult release(@PathVariable Integer periodId, @AuthenticationPrincipal User user) {
        return reportService.releasePeriod(periodId, actorOf(user));
    }

    // ─── Phụ huynh: chỉ bản đã phát hành ───

    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] Released report cards of the parent's children")
    @PostMapping("/api/app/period-reports/by-parent")
    public List<ReleasedPeriodReport> byParent(@Valid @RequestBody StudentIdsRequest request,
                                               @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer parentId = callerContextService.requireParent(ctx, null);
        // Mỗi học viên phải là con mình. Root lấy từ CON (phụ huynh không có tenant), không từ client.
        var children = callerContextService.requireStudents(ctx, request.studentIds());
        return children.stream()
                .map(com.moovpark.moovparkbackend.models.Student::getRootTenantId)
                .filter(java.util.Objects::nonNull).distinct()
                .flatMap(root -> reportService.releasedForStudents(
                        children.stream().filter(c -> root.equals(c.getRootTenantId()))
                                .map(com.moovpark.moovparkbackend.models.Student::getId).toList(), root, parentId).stream())
                .toList();
    }

    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] One released report card of the parent's child")
    @GetMapping("/api/app/period-reports/{id}")
    public ReleasedPeriodReport releasedById(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        requireOwnChild(id, user);
        return reportService.releasedById(id, callerContextService.resolve(user).parentId());
    }

    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] Parent confirms having seen the released report card (again after every correction)")
    @PostMapping("/api/app/period-reports/{id}/acknowledge")
    public ReleasedPeriodReport acknowledge(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        requireOwnChild(id, user);
        return reportService.acknowledge(id, callerContextService.resolve(user).parentId());
    }

    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] PDF of a released report card of the parent's child")
    @GetMapping("/api/app/period-reports/{id}/report.pdf")
    public ResponseEntity<byte[]> releasedPdf(@PathVariable Integer id, @RequestParam(required = false) String lang,
                                              @AuthenticationPrincipal User user) {
        requireOwnChild(id, user);
        ReportDetail detail = reportService.pdfViewReleased(id, lang);
        var student = callerContextService.requireStudent(callerContextService.resolve(user), detail.studentId());
        return pdfResponse(id, renderReleased(id, detail, student.getRootTenantId(), lang));
    }

    // ─── Helpers ───

    /** Phiếu phải thuộc con của phụ huynh. 404 (không 403) cho phiếu của trẻ khác: không lộ phiếu có tồn tại hay không. */
    private void requireOwnChild(Integer reportId, User user) {
        CallerContext ctx = callerContextService.resolve(user);
        callerContextService.requireParent(ctx, null);
        Integer studentId = reportService.studentIdOf(reportId);
        if (!ctx.studentIds().contains(studentId)) {
            throw new ResourceNotFoundException("Report card not found: " + reportId);
        }
    }

    private byte[] renderPdf(ReportDetail detail, Integer rootTenantId, String lang) {
        ReportTemplateDetail template = null;
        if (detail.reportTemplateId() != null) {
            try {
                template = templateService.getTemplateDetail(detail.reportTemplateId(), rootTenantId);
            } catch (ResourceNotFoundException ignored) {
                // Mẫu đã xoá — renderer tự rơi về dạng phẳng từ snapshot trong results.
            }
        }
        return pdfService.renderReport(detail, template, lang);
    }

    /**
     * Nội dung đang sửa → PDF: trung tâm có layout khối đang công bố thì in theo layout (khổ giấy, chiều chữ, song ngữ…), chưa có thì
     * dùng bộ dựng cũ theo mẫu {@code ReportTemplate}.
     */
    private byte[] renderWorking(Integer id, ReportActor actor, Integer rootTenantId, String lang) {
        var detail = reportService.get(id, actor);
        if (detail.summary().status() == com.moovpark.moovparkbackend.models.enums.ReportStatus.APPROVED) {
            var published = reportService.publishedLayout(id);
            if (published.isPresent()) {
                String primary = com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService.primaryOf(published.get(), lang);
                return layoutPdfService.render(published.get(), reportService.layoutViewPublished(id, actor, primary), lang);
            }
        }
        var layout = layoutService.active(rootTenantId, reportService.classIdOf(id));
        if (layout.isPresent()) {
            String primary = com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService.primaryOf(layout.get(), lang);
            return layoutPdfService.render(layout.get(), reportService.layoutView(id, actor, primary), lang);
        }
        return renderPdf(reportService.pdfView(id, actor, lang), rootTenantId, lang);
    }

    private byte[] renderReleased(Integer id, ReportDetail legacy, Integer rootTenantId, String lang) {
        var layout = reportService.publishedLayout(id);
        if (layout.isPresent()) {
            String primary = com.moovpark.moovparkbackend.services.impl.ReportLayoutPdfService.primaryOf(layout.get(), lang);
            return layoutPdfService.render(layout.get(), reportService.layoutViewReleased(id, primary), lang);
        }
        return renderPdf(legacy, rootTenantId, lang);
    }

    private ResponseEntity<byte[]> pdfResponse(Integer id, byte[] pdf) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"report-card-" + id + ".pdf\"")
                .body(pdf);
    }

    /**
     * Caller → người thao tác. Nhân sự chi nhánh cần được trung tâm mẹ uỷ quyền {@code MANAGE_REPORTS} (như phiếu cũ);
     * phụ huynh và quản trị hệ thống bị chặn ở {@code templateScope}.
     */
    private ReportActor actorOf(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        TemplateScope scope = callerContextService.templateScope(ctx);
        if (scope.isBranch()) {
            delegationGuard.assertDelegated(scope.branchId(), DelegatedCapability.MANAGE_REPORTS);
        }
        boolean owner = ctx.persona() == Persona.ROOT_OWNER || ctx.persona() == Persona.BRANCH_OWNER;
        boolean academic = !owner && ctx.persona() != Persona.TEACHER && ctx.role() == StaffRole.ACADEMIC;
        if (!ctx.isTeacher() && !owner && !academic) {
            // Lễ tân, kinh doanh... không có việc gì với học bạ.
            throw new ForbiddenException("Your role cannot work with report cards.");
        }
        return new ReportActor(user.getId(), scope.rootTenantId(), scope.branchId(),
                ctx.isTeacher() ? ctx.teacherId() : null, owner, academic);
    }
}
