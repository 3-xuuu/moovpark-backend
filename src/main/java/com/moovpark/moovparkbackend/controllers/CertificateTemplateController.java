package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.SaveCertificateTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CertificateTemplateService;
import com.moovpark.moovparkbackend.services.impl.CertificateTemplatePdfService;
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

/**
 * CertificateTemplateController — CRUD mẫu chứng chỉ + preview PDF.
 *
 * <p>Mirror {@link ReportTemplateController}: scope theo rootTenantId resolve từ
 * JWT (server-authoritative), không trust query param. PARTNER (zone admin)
 * login → promote lên parent (Complex/Center).</p>
 */
@RestController
@RequestMapping("/api/certificate-templates")
@RequiredArgsConstructor
@Tag(name = "Certificate Templates", description = "Certificate Template builder (root tenant scoped)")
public class CertificateTemplateController {

    private final CertificateTemplateService templateService;
    private final CertificateTemplatePdfService pdfService;
    private final PartnerRepository partnerRepository;

    /** Resolve rootTenantId từ JWT (xem ReportTemplateController#resolveRootTenantId). */
    private Integer resolveRootTenantId(User user, Integer fallback) {
        if (user == null) return fallback;
        return partnerRepository.findByUserId(user.getId())
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElse(fallback);
    }

    @Operation(summary = "List certificate templates (root tenant scope)")
    @GetMapping
    public ResponseEntity<List<CertificateTemplateResponse>> getTemplates(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.getTemplates(rootTenantId, status));
    }

    @Operation(summary = "Get full certificate template detail")
    @GetMapping("/{id}/detail")
    public ResponseEntity<CertificateTemplateDetail> getDetail(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.getTemplateDetail(id, rootTenantId));
    }

    @Operation(summary = "Create a certificate template")
    @PostMapping
    public ResponseEntity<CertificateTemplateDetail> create(
            @Valid @RequestBody SaveCertificateTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, rootTenantId));
    }

    @Operation(summary = "Update a certificate template")
    @PutMapping("/{id}")
    public ResponseEntity<CertificateTemplateDetail> update(
            @PathVariable Integer id,
            @Valid @RequestBody SaveCertificateTemplateRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(templateService.updateTemplate(id, request, rootTenantId));
    }

    @Operation(summary = "Delete a certificate template")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        templateService.deleteTemplate(id, rootTenantId);
    }

    /** Preview PDF (dữ liệu mẫu) theo branding — inline, không lưu. */
    @Operation(summary = "Render a sample PDF preview of the certificate template")
    @GetMapping("/{id}/preview.pdf")
    public ResponseEntity<byte[]> previewPdf(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        CertificateTemplateDetail detail = templateService.getTemplateDetail(id, rootTenantId);
        byte[] pdf = pdfService.renderPreview(detail);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"certificate-template-" + id + "-preview.pdf\"")
                .body(pdf);
    }
}
