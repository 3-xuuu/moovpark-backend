package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.TemplateScopeResolver;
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
    private final ReportTemplatePdfService pdfService;
    private final TemplateScopeResolver scopeResolver;

    @Operation(summary = "Get report templates (branch-aware: zone=own+root, teacher=all)")
    @GetMapping
    public ResponseEntity<List<ReportTemplateResponse>> getTemplates(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        // status optional: teacher app truyền PUBLISHED để ẩn template nháp;
        // admin bỏ trống → thấy tất cả.
        return ResponseEntity.ok(
                templateService.getTemplates(scope.rootTenantId(), scope.branchId(), scope.allBranches(),
                        scope.branchIds(), status));
    }

    @Operation(summary = "Get report templates for a specific course")
    @GetMapping("/by-course")
    public ResponseEntity<List<ReportTemplateResponse>> getTemplatesByCourse(
            @RequestParam Integer partnerId,
            @RequestParam Integer courseId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.ok(
                templateService.getTemplatesByCourse(scope.rootTenantId(), scope.branchId(), scope.allBranches(),
                        scope.branchIds(), courseId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "Create a report template")
    @PostMapping
    public ResponseEntity<ReportTemplateResponse> createTemplate(
            @Valid @RequestBody CreateReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "Update a report template")
    @PutMapping("/{id}")
    public ResponseEntity<ReportTemplateResponse> updateTemplate(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.ok(templateService.updateTemplate(id, request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "Delete a report template")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        templateService.deleteTemplate(id, scope.rootTenantId(), scope.branchId());
    }

    // ══════════════════════════════════════════════════════════════
    //          Structured template (V20260602) — builder + PDF
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "Get full structured template (sections + criteria + branding)")
    @GetMapping("/{id}/detail")
    public ResponseEntity<ReportTemplateDetail> getDetail(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.ok(templateService.getTemplateDetail(id, scope.rootTenantId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "Create a structured template (full snapshot)")
    @PostMapping("/structured")
    public ResponseEntity<ReportTemplateDetail> createStructured(
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createStructured(request, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC')")
    @Operation(summary = "Update a structured template (replaces sections/criteria)")
    @PutMapping("/{id}/structured")
    public ResponseEntity<ReportTemplateDetail> updateStructured(
            @PathVariable Integer id,
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        return ResponseEntity.ok(templateService.updateStructured(id, request, scope.rootTenantId(), scope.branchId()));
    }

    /**
     * Preview PDF (form trống) theo branding của template. Trả inline để FE
     * mở trong tab/iframe; không lưu file (preview ephemeral).
     */
    @Operation(summary = "Render a blank-form PDF preview of the template")
    @GetMapping("/{id}/preview.pdf")
    public ResponseEntity<byte[]> previewPdf(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, partnerId);
        ReportTemplateDetail detail = templateService.getTemplateDetail(id, scope.rootTenantId());
        byte[] pdf = pdfService.renderPreview(detail);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"template-" + id + "-preview.pdf\"")
                .body(pdf);
    }
}
