package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.BulkIssueRequest;
import com.moovpark.moovparkbackend.dto.request.CertificateRequests.IssueCertificateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.BulkIssueResult;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateStudentDetail;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateStudentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.services.CertificateService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TemplateScope;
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
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.repositories.CertificateStudentRepository certificateStudentRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;

    /**
     * Phạm vi chứng chỉ của caller từ {@link CallerContextService#templateScope}: root/branch/
     * staff/teacher như cũ; PARENT và SYSTEM_ADMIN → 403 thay vì fallback theo tham số client
     * (ROLE-AUDIT H12 FO-3, P0-4). {@code partnerId} client gửi KHÔNG là phạm vi.
     */
    private TemplateScope scopeOf(User user) {
        return callerContextService.templateScope(callerContextService.resolve(user));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    /** @deprecated Use paginated GET /api/certificates. */
    @Deprecated
    @Operation(summary = "[WEB-LEGACY] List unpaginated certificates")
    @GetMapping("/api/certificates/all")
    public ResponseEntity<List<CertificateStudentResponse>> getCertificateStudentsLegacy(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(certificateService.getCertificateStudents(
                scope.rootTenantId(), scope.branchId()));
    }

    @Operation(summary = "[WEB] Page certificates + search (student name / certificate title)")
    @GetMapping("/api/certificates")
    public ResponseEntity<Page<CertificateStudentResponse>> pageCertificates(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User user) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(certificateService.pageCertificateStudents(
                scope.rootTenantId(), scope.branchId(), search, pageable));
    }

    @Operation(summary = "[WEB] Search certificates by student name")
    @GetMapping("/api/certificates/search")
    public ResponseEntity<List<CertificateStudentResponse>> searchCertificates(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.ok(certificateService.searchCertificateStudents(
                scope.rootTenantId(), scope.branchId(), keyword));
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
            // Lớp được cấp (tuỳ chọn): học viên COMPLETED ở lớp này thì cấp thẳng; còn lại phải có lý do ngoại lệ.
            @RequestParam(required = false) Integer classId,
            @RequestParam(required = false) String overrideReason,
            @RequestPart("image") MultipartFile imageFile,
            @AuthenticationPrincipal User user) {
        // Scope caller (staff-aware) → service guard chặn cấp cert chéo zone.
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(certificateService.createCertificate(
                        studentId, title, imageFile, classId, overrideReason, scope.rootTenantId(), scope.branchId()));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Issue a GENERATED certificate from a template (auto PDF, no upload)")
    @PostMapping("/api/certificates/issue")
    public ResponseEntity<CertificateStudentDetail> issueCertificate(
            @Valid @RequestBody IssueCertificateRequest request,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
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
        TemplateScope scope = scopeOf(user);
        Integer classRootId = partnerRepository.findById(clazz.getPartnerId())
                .map(partner -> partner.resolveTenantRootId()).orElse(null);
        if (!scope.rootTenantId().equals(classRootId)
                || (scope.branchId() != null && !scope.branchId().equals(clazz.getPartnerId()))) {
            throw new ForbiddenException("Class is outside your tenant scope.");
        }
        return ResponseEntity.ok(certificateService.getCertifiedStudentIdsForClass(classId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Issue certificates for every student who completed the class (L4)")
    @PostMapping("/api/certificates/class/{classId}/issue-bulk")
    public ResponseEntity<BulkIssueResult> issueForClass(
            @PathVariable Integer classId,
            @Valid @RequestBody BulkIssueRequest request,
            @AuthenticationPrincipal User user) {
        TemplateScope scope = scopeOf(user);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(certificateService.issueForClass(classId, request, scope.rootTenantId(), scope.branchId()));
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
        TemplateScope scope = scopeOf(user);
        certificateService.deleteCertificate(id, scope.rootTenantId(), scope.branchId());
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
        CallerContext ctx = callerContextService.resolve(user);
        callerContextService.requireParent(ctx, null);
        if (studentIds == null || studentIds.isEmpty()) {
            throw new ForbiddenException("Parents may only view certificates for their own children.");
        }
        callerContextService.requireStudents(ctx, studentIds); // con mình, else 403
        return ResponseEntity.ok(certificateService.getCertificatesByStudentIds(studentIds));
    }

    /**
     * Ai đọc được chứng chỉ nào — rẽ nhánh PARENT TRƯỚC khi chạm tới phạm vi tenant
     * (quy tắc chung từ 21/09/2026: quyền của phụ huynh đi qua đứa con).
     */
    private void assertCertificateReadable(User user, Integer certificateId) {
        var certificate = certificateStudentRepository.findById(certificateId)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found: " + certificateId));
        // requireStudent rẽ theo persona: PARENT → con mình; TEACHER → học viên lớp mình dạy;
        // root → cùng rootTenantId; chi nhánh → học viên có lớp trong chi nhánh. Không đi qua
        // phạm vi tenant cho phụ huynh, không tin partnerId.
        callerContextService.requireStudent(callerContextService.resolve(user), certificate.getStudentId());
    }
}
