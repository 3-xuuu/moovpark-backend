package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.*;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.ReportTemplateService;
import com.moovpark.moovparkbackend.services.impl.ReportTemplatePdfService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/report-templates")
@RequiredArgsConstructor
@Tag(name = "Report Templates", description = "Report Template CRUD (root tenant scoped, V20260516)")
public class ReportTemplateController {

    private final ReportTemplateService templateService;
    private final ReportTemplatePdfService pdfService;
    private final PartnerRepository partnerRepository;

    // ──────────────────── Helper: resolve effective rootTenantId ────────────────────

    /**
     * Resolve rootTenantId tu JWT user, KHONG trust query param tu client.
     *
     * <p>WHY server-authoritative:
     * <ul>
     *   <li>CENTER/COMPLEX login: JWT.partnerId = self.id = rootTenantId → OK.</li>
     *   <li>PARTNER (zone admin) login: JWT.partnerId = zone.id ≠ rootTenantId.
     *       Tu phai promote len {@code partner.parentId} (= Complex/Center).</li>
     *   <li>TEACHER login: khong co Partner row → JWT.partnerId da chua
     *       teacher.rootTenantId (TokenClaimsBuilder). Fallback dung query param.</li>
     * </ul>
     *
     * <p>WHY ignore client param: client (web) hien gui {@code partnerId} = JWT
     * partnerId raw, khong promote. Doi vai client cung sua = N place. Server
     * resolve 1 lan = 1 place — clean architecture.</p>
     */
    private Integer resolveRootTenantId(User user, Integer fallback) {
        if (user == null) return fallback;
        return partnerRepository.findByUserId(user.getId())
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElse(fallback);
    }

    @Operation(summary = "Get all report templates (root tenant scope)")
    @GetMapping
    public ResponseEntity<List<ReportTemplateResponse>> getTemplates(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        // status optional: teacher app truyền PUBLISHED để ẩn template nháp;
        // admin bỏ trống → thấy tất cả.
        return ResponseEntity.ok(templateService.getTemplates(rootTenantId, status));
    }

    @Operation(summary = "Get report templates for a specific course")
    @GetMapping("/by-course")
    public ResponseEntity<List<ReportTemplateResponse>> getTemplatesByCourse(
            @RequestParam Integer partnerId,
            @RequestParam Integer courseId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.getTemplatesByCourse(rootTenantId, courseId));
    }

    @Operation(summary = "Create a report template")
    @PostMapping
    public ResponseEntity<ReportTemplateResponse> createTemplate(
            @Valid @RequestBody CreateReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, rootTenantId));
    }

    @Operation(summary = "Update a report template")
    @PutMapping("/{id}")
    public ResponseEntity<ReportTemplateResponse> updateTemplate(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.updateTemplate(id, request, rootTenantId));
    }

    @Operation(summary = "Delete a report template")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        templateService.deleteTemplate(id, rootTenantId);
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
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.getTemplateDetail(id, rootTenantId));
    }

    @Operation(summary = "Create a structured template (full snapshot)")
    @PostMapping("/structured")
    public ResponseEntity<ReportTemplateDetail> createStructured(
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createStructured(request, rootTenantId));
    }

    @Operation(summary = "Update a structured template (replaces sections/criteria)")
    @PutMapping("/{id}/structured")
    public ResponseEntity<ReportTemplateDetail> updateStructured(
            @PathVariable Integer id,
            @Valid @RequestBody SaveReportTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.updateStructured(id, request, rootTenantId));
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
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        ReportTemplateDetail detail = templateService.getTemplateDetail(id, rootTenantId);
        byte[] pdf = pdfService.renderPreview(detail);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"template-" + id + "-preview.pdf\"")
                .body(pdf);
    }
}
