package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.IssueCertificateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateStudentDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateStudentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.services.CertificateService;
import com.moovpark.moovparkbackend.services.TemplateScopeResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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
 * CertificateController — Student certificate management (web CRUD + mobile read-only).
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
@Tag(name = "Certificates", description = "Student Certificate Management — [APP] mobile, [WEB] web portal")
public class CertificateController {

    private final CertificateService certificateService;
    private final TemplateScopeResolver scopeResolver;
    private final com.moovpark.moovparkbackend.repositories.CertificateStudentRepository certificateStudentRepository;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;

    // Delegate sang TemplateScopeResolver (staff-aware): root = complex thực sự kể
    //   cả khi caller là STAFF ở chi nhánh (ACADEMIC zone) → thấy mẫu/cert đúng pool;
    //   branchId = zone để cô lập cert theo chi nhánh. Xem TemplateScopeResolver.
    private Integer resolveRootTenantId(User user, Integer fallback) {
        return scopeResolver.resolve(user, fallback).rootTenantId();
    }

    /** Zone id để CÔ LẬP cert theo chi nhánh (null = root/teacher → toàn pool). */
    private Integer resolveBranchId(User user) {
        return scopeResolver.resolve(user, null).branchId();
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /** @deprecated Use paginated GET /api/certificates. */
    @Deprecated
    @Operation(summary = "[WEB-LEGACY] List unpaginated certificates")
    @GetMapping("/api/certificates/all")
    public ResponseEntity<List<CertificateStudentResponse>> getCertificateStudentsLegacy(
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(certificateService.getCertificateStudents(
                resolveRootTenantId(user, partnerId), resolveBranchId(user)));
    }

    @Operation(summary = "[WEB] Page certificates + search (student name / certificate title)")
    @GetMapping("/api/certificates")
    public ResponseEntity<Page<CertificateStudentResponse>> pageCertificates(
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User user) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        return ResponseEntity.ok(certificateService.pageCertificateStudents(
                rootTenantId, resolveBranchId(user), search, pageable));
    }

    @Operation(summary = "[WEB] Search certificates by student name")
    @GetMapping("/api/certificates/search")
    public ResponseEntity<List<CertificateStudentResponse>> searchCertificates(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(certificateService.searchCertificateStudents(
                resolveRootTenantId(user, partnerId), resolveBranchId(user), keyword));
    }

    @Operation(summary = "[WEB] Get certificate details")
    @GetMapping("/api/certificates/{id}")
    public ResponseEntity<CertificateStudentDetail> getCertificateDetail(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        assertCertificateReadable(user, id);
        return ResponseEntity.ok(certificateService.getCertificateDetail(id));
    }

    // [D] GET cert/pdf mở cho parent (family-web đọc). Cấp/xoá chứng chỉ chỉ staff.
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Create a certificate for a student (uploads image, sets status to Finish)")
    @PostMapping(value = "/api/certificates", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CertificateStudentDetail> createCertificate(
            @RequestParam Integer studentId,
            @RequestParam(required = false) String title,
            @RequestPart("image") MultipartFile imageFile,
            @AuthenticationPrincipal User user) {
        // Scope caller (staff-aware) → service guard chặn cấp cert chéo zone.
        var scope = scopeResolver.resolve(user, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(certificateService.createCertificate(
                        studentId, title, imageFile, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Issue a GENERATED certificate from a template (auto PDF, no upload)")
    @PostMapping("/api/certificates/issue")
    public ResponseEntity<CertificateStudentDetail> issueCertificate(
            @Valid @RequestBody IssueCertificateRequest request,
            @AuthenticationPrincipal User user) {
        var scope = scopeResolver.resolve(user, null);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(certificateService.issueCertificate(
                        request, scope.rootTenantId(), scope.branchId()));
    }

    /**
     * [WEB] Render PDF chứng chỉ GENERATED. Blob inline (FE mở tab/in). Chứng chỉ
     * upload tay (template null) → service ném IllegalState → advice trả 400/500.
     */
    @Operation(summary = "[WEB] Student IDs already certified (generated) for a class")
    @GetMapping("/api/certificates/class/{classId}/certified-students")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    public ResponseEntity<List<Integer>> certifiedStudents(
            @PathVariable Integer classId, @AuthenticationPrincipal User user) {
        var clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        var scope = scopeResolver.resolve(user, null);
        Integer classRootId = partnerRepository.findById(clazz.getPartnerId())
                .map(partner -> partner.resolveTenantRootId()).orElse(null);
        if (!scope.rootTenantId().equals(classRootId)
                || (scope.branchId() != null && !scope.branchId().equals(clazz.getPartnerId()))) {
            throw new ForbiddenException("Class is outside your tenant scope.");
        }
        return ResponseEntity.ok(certificateService.getCertifiedStudentIdsForClass(classId));
    }

    @Operation(summary = "[WEB] Render PDF of a generated certificate")
    @GetMapping("/api/certificates/{id}/certificate.pdf")
    public ResponseEntity<byte[]> certificatePdf(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        assertCertificateReadable(user, id);
        byte[] pdf = certificateService.renderCertificatePdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"certificate-" + id + ".pdf\"")
                .body(pdf);
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Delete a certificate and its image file")
    @DeleteMapping("/api/certificates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCertificate(@PathVariable Integer id,
                                  @AuthenticationPrincipal User user) {
        certificateService.deleteCertificate(id, resolveRootTenantId(user, null), resolveBranchId(user));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Lấy certificate của các con. Thay thế endpoint .NET cũ
     * {@code /api/Kidsmoov/getCertificate/ForStudent}.
     */
    @Operation(summary = "[APP] Get certificates by student IDs (for Parent)")
    @GetMapping("/api/app/certificates/for-student")
    public ResponseEntity<List<CertificateStudentResponse>> getAppCertificatesByStudents(
            @RequestParam List<Integer> studentIds,
            @AuthenticationPrincipal User user) {
        Integer parentId = parentRepository.findByUserId(user.getId()).map(p -> p.getId())
                .orElseThrow(() -> new ForbiddenException("Only parents may view child certificates."));
        if (studentIds == null || !studentIds.stream().allMatch(studentId ->
                studentRepository.findById(studentId)
                        .map(student -> parentId.equals(student.getParentId())).orElse(false))) {
            throw new ForbiddenException("Parents may only view certificates for their own children.");
        }
        return ResponseEntity.ok(certificateService.getCertificatesByStudentIds(studentIds));
    }

    private void assertCertificateReadable(User user, Integer certificateId) {
        var certificate = certificateStudentRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found: " + certificateId));
        var student = studentRepository.findById(certificate.getStudentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found."));
        if (user.getRoles().contains(com.moovpark.moovparkbackend.models.enums.UserRole.PARENT)) {
            Integer parentId = parentRepository.findByUserId(user.getId()).map(p -> p.getId()).orElse(null);
            if (parentId == null || !parentId.equals(student.getParentId())) {
                throw new ForbiddenException("Parents may only view their own child's certificate.");
            }
            return;
        }
        Integer rootId = resolveRootTenantId(user, null);
        if (rootId == null || !rootId.equals(student.getRootTenantId())) {
            throw new ForbiddenException("Certificate is outside your tenant scope.");
        }
    }
}
