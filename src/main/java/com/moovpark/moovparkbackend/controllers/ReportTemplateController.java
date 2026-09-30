package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.dto.request.ReportTemplateSkillSuggestionRequests.ReviewRequest;
import com.moovpark.moovparkbackend.dto.response.ReportTemplateSkillSuggestionResponses.SkillSuggestionResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.ReportTemplateSkillSuggestionService;
import com.moovpark.moovparkbackend.services.CallerContextService;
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

// [D] GET template mở cho TEACHER (teacher-web đọc để soạn report). Mutation builder chỉ staff.
@RestController
@RequestMapping("/api/report-templates")
@RequiredArgsConstructor
@Tag(name = "Report Templates", description = "Report Template CRUD (root tenant scoped, V20260516)")
public class ReportTemplateController {

    private final ReportTemplateService templateService;
    private final ReportTemplateSkillSuggestionService skillSuggestionService;
    private final ReportTemplatePdfService pdfService;
    private final CallerContextService callerContextService;

    /**
     * Phạm vi mẫu từ {@link CallerContextService#templateScope}. {@code partnerId} client gửi
     * KHÔNG là phạm vi (giữ tham số để client cũ không 400). PARENT/SYSTEM_ADMIN → 403.
     */
    private TemplateScope scopeOf(User user) {
        return callerContextService.templateScope(callerContextService.resolve(user));
    }

    @Operation(summary = "Get report templates (branch-aware: zone=own+root, teacher=all)")
    @GetMapping
    public ResponseEntity<List<ReportTemplateResponse>> getTemplates(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        // status optional: teacher app truyền PUBLISHED để ẩn template nháp;
        // admin bỏ trống → thấy tất cả.
        return ResponseEntity.ok(
                templateService.getTemplates(scope.rootTenantId(), scope.branchId(), scope.allBranches(),
                        scope.branchIds(), status));
    }

    @Operation(summary = "Get report templates for a specific course")
    @GetMapping("/by-course")
    public ResponseEntity<List<ReportTemplateResponse>> getTemplatesByCourse(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam Integer courseId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(
                templateService.getTemplatesByCourse(scope.rootTenantId(), scope.branchId(), scope.allBranches(),
                        scope.branchIds(), courseId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Create a report template")
    @PostMapping
    public ResponseEntity<ReportTemplateResponse> createTemplate(
            @Valid @RequestBody CreateReportTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Update a report template")
    @PutMapping("/{id}")
    public ResponseEntity<ReportTemplateResponse> updateTemplate(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateReportTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.updateTemplate(id, request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Delete a report template")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        templateService.deleteTemplate(id, scope.rootTenantId(), scope.branchId());
    }

    // ══════════════════════════════════════════════════════════════
    //          Structured template (V20260602) — builder + PDF
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "Get full structured template (sections + criteria + branding)")
    @GetMapping("/{id}/detail")
    public ResponseEntity<ReportTemplateDetail> getDetail(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.getTemplateDetail(id, scope.rootTenantId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Create a structured template (full snapshot)")
    @PostMapping("/structured")
    public ResponseEntity<ReportTemplateDetail> createStructured(
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createStructured(request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Update a structured template (replaces sections/criteria)")
    @PutMapping("/{id}/structured")
    public ResponseEntity<ReportTemplateDetail> updateStructured(
            @PathVariable Integer id,
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.updateStructured(id, request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Assign or clear canonical skill keys for template sections")
    @PatchMapping("/{id}/skill-mappings")
    public ResponseEntity<ReportTemplateDetail> updateSkillMappings(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateSectionSkillMappingsRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.updateSkillMappings(
                id, request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Generate staged AI skill suggestions for unmapped legacy sections")
    @PostMapping("/{id}/skill-suggestions")
    public ResponseEntity<List<SkillSuggestionResponse>> generateSkillSuggestions(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(skillSuggestionService.generate(id, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "List staged AI skill suggestions")
    @GetMapping("/{id}/skill-suggestions")
    public ResponseEntity<List<SkillSuggestionResponse>> listSkillSuggestions(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(skillSuggestionService.list(id, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "Accept or reject staged AI skill suggestions")
    @PatchMapping("/{id}/skill-suggestions")
    public ResponseEntity<List<SkillSuggestionResponse>> reviewSkillSuggestions(
            @PathVariable Integer id,
            @Valid @RequestBody ReviewRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(skillSuggestionService.review(
                id, request, scope.rootTenantId(), scope.branchId(), user.getId()));
    }

    /**
     * Preview PDF (form trống) theo branding của template. Trả inline để FE
     * mở trong tab/iframe; không lưu file (preview ephemeral).
     */
    @Operation(summary = "Render a blank-form PDF preview of the template")
    @GetMapping("/{id}/preview.pdf")
    public ResponseEntity<byte[]> previewPdf(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String lang,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        ReportTemplateDetail detail = templateService.getTemplateDetail(id, scope.rootTenantId());
        byte[] pdf = pdfService.renderPreview(detail, lang);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"template-" + id + "-preview.pdf\"")
                .body(pdf);
    }
}
