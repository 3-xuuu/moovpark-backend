package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.SaveCertificateTemplateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CertificateTemplateService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TemplateScope;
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
import org.springframework.security.access.prepost.PreAuthorize;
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
    private final CallerContextService callerContextService;

    /**
     * Phạm vi mẫu từ {@link CallerContextService#templateScope}. {@code partnerId} client gửi
     * KHÔNG là phạm vi (giữ tham số để client cũ không 400). PARENT/SYSTEM_ADMIN → 403.
     */
    private TemplateScope scopeOf(User user) {
        return callerContextService.templateScope(callerContextService.resolve(user));
    }

    @Operation(summary = "List certificate templates (branch-aware: own + inherited root)")
    @GetMapping
    public ResponseEntity<List<CertificateTemplateResponse>> getTemplates(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.getTemplates(scope.rootTenantId(), scope.branchId(), status));
    }

    @Operation(summary = "Get full certificate template detail")
    @GetMapping("/{id}/detail")
    public ResponseEntity<CertificateTemplateDetail> getDetail(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.getTemplateDetail(id, scope.rootTenantId()));
    }

    @Operation(summary = "Create a certificate template")
    @PostMapping
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<CertificateTemplateDetail> create(
            @Valid @RequestBody SaveCertificateTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(templateService.createTemplate(request, scope.rootTenantId(), scope.branchId()));
    }

    @Operation(summary = "Update a certificate template")
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<CertificateTemplateDetail> update(
            @PathVariable Integer id,
            @Valid @RequestBody SaveCertificateTemplateRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(templateService.updateTemplate(id, request, scope.rootTenantId(), scope.branchId()));
    }

    @Operation(summary = "Delete a certificate template")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        templateService.deleteTemplate(id, scope.rootTenantId(), scope.branchId());
    }

    /** Preview PDF (dữ liệu mẫu) theo branding — inline, không lưu. */
    @Operation(summary = "Render a sample PDF preview of the certificate template")
    @GetMapping("/{id}/preview.pdf")
    public ResponseEntity<byte[]> previewPdf(
            @PathVariable Integer id,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        CertificateTemplateDetail detail = templateService.getTemplateDetail(id, scope.rootTenantId());
        byte[] pdf = pdfService.renderPreview(detail);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"certificate-template-" + id + "-preview.pdf\"")
                .body(pdf);
    }
}
