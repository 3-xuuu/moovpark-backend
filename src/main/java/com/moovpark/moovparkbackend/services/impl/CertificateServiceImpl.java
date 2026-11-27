package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CertificateRequests.BulkIssueRequest;
import com.moovpark.moovparkbackend.dto.request.CertificateRequests.IssueCertificateRequest;
import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.CertificateService;
import com.moovpark.moovparkbackend.services.CertificateTemplateService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.StudentScopeGuard;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CertificateServiceImpl implements CertificateService {

    private static final long MAX_CERT_IMAGE_SIZE = 10 * 1024 * 1024; // 10MB

    private final CertificateStudentRepository certificateRepository;
    private final StudentRepository studentRepository;
    private final ClassRepository classRepository;
    private final FileService fileService;
    private final PlanQuotaValidator quotaValidator;
    private final CertificateTemplateService templateService;
    private final CertificateTemplatePdfService pdfService;
    private final StudentScopeGuard studentScopeGuard;
    private final DelegationGuard delegationGuard;
    private final com.moovpark.moovparkbackend.repositories.StudentClassRepository studentClassRepository;
    private final com.moovpark.moovparkbackend.repositories.CourseRepository courseRepository;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.ParentRepository parentRepository;
    private final com.moovpark.moovparkbackend.services.NotificationService notificationService;
    private final com.moovpark.moovparkbackend.services.TenantLanguageService tenantLanguageService;

    /** URL công khai của chính backend — QR trên chứng chỉ trỏ về trang xác thực của backend. */
    @Value("${app.backend.public-base-url}")
    private String backendPublicBaseUrl;

    /** Bảng chữ bỏ ký tự dễ nhầm (0/O, 1/I/L); 12 ký tự ≈ 60 bit nên không dò ra được bằng cách thử. */
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

    @Override
    @Transactional(readOnly = true)
    public List<CertificateStudentResponse> getCertificateStudents(Integer rootTenantId, Integer branchId) {
        // branchId != null (zone) -> chỉ cert của lớp thuộc zone; null -> toàn pool root.
        var certs = branchId != null
                ? certificateRepository.findWithStudentDetailsByZone(branchId)
                : certificateRepository.findWithStudentDetailsByPartnerId(rootTenantId);
        return certs.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CertificateStudentResponse> searchCertificateStudents(Integer rootTenantId, Integer branchId, String keyword) {
        var certs = branchId != null
                ? certificateRepository.searchByZoneAndKeyword(branchId, keyword)
                : certificateRepository.searchByPartnerAndKeyword(rootTenantId, keyword);
        return certs.stream().map(this::toResponse).toList();
    }

    /**
     * Paginated certificate list — 2-query pattern (JOIN FETCH student+parent gây multiplication).
     */
    @Override
    @Transactional(readOnly = true)
    public Page<CertificateStudentResponse> pageCertificateStudents(Integer rootTenantId, Integer branchId, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();
        Page<Integer> idPage = branchId != null
                ? certificateRepository.pageCertificateIdsByZone(branchId, normalizedSearch, pageable)
                : certificateRepository.pageCertificateIdsByPartner(rootTenantId, normalizedSearch, pageable);
        if (idPage.isEmpty()) return new PageImpl<>(List.of(), pageable, idPage.getTotalElements());

        List<Integer> orderedIds = idPage.getContent();
        List<CertificateStudent> certs = certificateRepository.findByIdInWithStudentDetails(orderedIds);

        Map<Integer, CertificateStudent> byId = certs.stream()
                .collect(Collectors.toMap(CertificateStudent::getId, c -> c, (a, b) -> a));

        List<CertificateStudentResponse> content = orderedIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .map(this::toResponse)
                .toList();

        return new PageImpl<>(content, pageable, idPage.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CertificateStudentResponse> getCertificatesByStudentIds(List<Integer> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return List.of();
        }
        return certificateRepository.findWithStudentDetailsByStudentIdIn(studentIds).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CertificateStudentDetail getCertificateDetail(Integer id) {
        CertificateStudent cert = findOrThrow(id);
        return toDetail(cert);
    }

    @Override
    @Transactional
    public CertificateStudentDetail createCertificate(Integer studentId, String title, MultipartFile imageFile,
                                                      Integer classId, String overrideReason,
                                                      Integer rootTenantId, Integer branchId) {
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_CERTIFICATES);
        // Guard IDOR: HS phải thuộc scope caller (root pool / zone nhà+khách) —
        // chặn cấp cert cho HS zone khác qua crafted request. Kiểm TRƯỚC mọi I/O.
        studentScopeGuard.assertInScope(studentId, rootTenantId, branchId);

        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found for ID: " + studentId));

        // Feature gate: Trial không được cấp chứng chỉ (tính năng trả phí).
        // Scope theo tenant root của học sinh; gate TRƯỚC khi upload để tránh ghi file rác.
        quotaValidator.assertFeatureAllowed(PlanFeature.CERTIFICATES, student.getRootTenantId());

        // Kiểm điều kiện TRƯỚC khi ghi file để chặn không để lại ảnh rác.
        String reasonToKeep = eligibilityOverrideReason(studentId, classId, overrideReason);
        String imageUrl = fileService.saveImageFile(imageFile, "certificates", MAX_CERT_IMAGE_SIZE);

        CertificateStudent cert = CertificateStudent.builder()
                .studentId(studentId)
                .title(title)
                .image(imageUrl)
                .eligibilityOverrideReason(reasonToKeep)
                .build();
        certificateRepository.save(cert);

        // NOTE: KHÔNG đổi student.status (V20260604). "Hoàn thành" là theo TỪNG
        // lớp, không phải toàn cục — đổi global FINISH chặn HS đăng ký lớp khác
        // qua app (registerClass yêu cầu 'Currently studying'). Giữ status nguyên.
        return toDetail(cert, student);
    }

    /**
     * Cấp chứng chỉ GENERATED theo mẫu. Khác createCertificate (upload tay):
     * không có file ảnh — lưu link template + snapshot dữ liệu lúc cấp, PDF render
     * on-demand. Gate feature CERTIFICATES giống bản upload.
     */
    @Override
    @Transactional
    public CertificateStudentDetail issueCertificate(IssueCertificateRequest request,
                                                     Integer rootTenantId, Integer branchId) {
        if (branchId != null) delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_CERTIFICATES);
        // Guard IDOR: chặn cấp cert GENERATED cho HS ngoài phạm vi caller.
        studentScopeGuard.assertInScope(request.studentId(), rootTenantId, branchId);

        Student student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found for ID: " + request.studentId()));

        quotaValidator.assertFeatureAllowed(PlanFeature.CERTIFICATES, student.getRootTenantId());

        // Validate template thuộc đúng root tenant của học sinh (chống cấp chéo trung tâm).
        templateService.getTemplateDetail(request.templateId(), student.getRootTenantId());

        // Gắn lớp (optional): chặn cấp TRÙNG cùng HS + cùng lớp; lớp khác vẫn cấp
        // được. className lấy snapshot từ lớp nếu FE không gửi tường minh.
        String className = request.className();
        if (request.classId() != null) {
            if (certificateRepository.existsByStudentIdAndClassIdAndTemplateIdNotNull(
                    request.studentId(), request.classId())) {
                throw new BusinessException("This student already has a certificate for this class.");
            }
            if (className == null || className.isBlank()) {
                className = classRepository.findById(request.classId())
                        .map(ClassEntity::getClassName).orElse(null);
            }
        }
        String overrideReason = eligibilityOverrideReason(request.studentId(), request.classId(), request.overrideReason());

        CertificateStudent cert = CertificateStudent.builder()
                .studentId(request.studentId())
                .title(request.title())
                .templateId(request.templateId())
                .recipientName(student.getFullName())   // snapshot tên lúc cấp
                .classId(request.classId())
                .className(className)
                .courseName(request.courseName())
                .awardDate(request.awardDate() != null ? request.awardDate() : LocalDate.now())
                .verificationCode(newVerificationCode())
                .eligibilityOverrideReason(overrideReason)
                .build();
        certificateRepository.save(cert);
        notifyParent(student, cert);

        // KHÔNG đổi student.status (xem note ở createCertificate).
        return toDetail(cert, student);
    }

    /**
     * Điều kiện cấp chứng chỉ (UAT B4, quyết định Q2-b): chỉ cấp thẳng khi học viên đã được chốt COMPLETED ở lớp được cấp.
     * Mọi trường hợp khác (chưa gắn lớp, chưa ghi danh lớp đó, lớp chưa kết thúc nên chưa có kết luận, hoặc NOT_COMPLETED)
     * là cấp ngoại lệ: bắt buộc có lý do, lý do được lưu cùng chứng chỉ để kiểm tra sau. Dùng chung cho cấp theo mẫu và
     * cấp bằng tải ảnh. Cấp hàng loạt vốn chỉ chọn COMPLETED nên không đi qua đây.
     *
     * @return lý do ghi đè đã cắt gọn, hoặc null nếu cấp bình thường
     */
    private String eligibilityOverrideReason(Integer studentId, Integer classId, String overrideReason) {
        if (classId != null) {
            var enrollment = studentClassRepository.findByStudentIdAndClassId(studentId, classId).orElse(null);
            if (enrollment != null
                    && enrollment.getCompletionResult() == com.moovpark.moovparkbackend.models.enums.CompletionResult.COMPLETED) {
                return null;
            }
        }
        String reason = overrideReason == null ? "" : overrideReason.strip();
        if (reason.isEmpty()) {
            throw new BusinessException("CERTIFICATE_NOT_ELIGIBLE",
                    "This student has not been confirmed as having completed this class. Provide an override reason to issue the certificate anyway.");
        }
        return reason.length() > 500 ? reason.substring(0, 500) : reason;
    }

    @Override
    @Transactional
    public BulkIssueResult issueForClass(Integer classId, BulkIssueRequest request, Integer rootTenantId, Integer branchId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new ResourceNotFoundException("Class not found: " + classId));
        Integer classRoot = partnerRepository.findById(clazz.getPartnerId())
                .map(p -> p.resolveTenantRootId()).orElse(null);
        if (!rootTenantId.equals(classRoot) || (branchId != null && !branchId.equals(clazz.getPartnerId()))) {
            throw new ResourceNotFoundException("Class not found: " + classId);
        }
        String courseName = request.courseName();
        if ((courseName == null || courseName.isBlank()) && clazz.getCourseId() != null) {
            courseName = courseRepository.findById(clazz.getCourseId()).map(c -> c.getTitle()).orElse(null);
        }
        List<IssuedItem> items = new java.util.ArrayList<>();
        List<IssueFailure> failures = new java.util.ArrayList<>();
        int alreadyCertified = 0, notCompleted = 0;
        for (var enrollment : studentClassRepository.findByClassId(classId)) {
            if (enrollment.getStatus() != com.moovpark.moovparkbackend.models.enums.EnrollmentStatus.ACTIVE) continue;
            if (enrollment.getCompletionResult() != com.moovpark.moovparkbackend.models.enums.CompletionResult.COMPLETED) {
                notCompleted++;
                continue;
            }
            if (certificateRepository.existsByStudentIdAndClassIdAndTemplateIdNotNull(enrollment.getStudentId(), classId)) {
                alreadyCertified++;
                continue;
            }
            try {
                CertificateStudentDetail issued = issueCertificate(new IssueCertificateRequest(
                        enrollment.getStudentId(), request.templateId(), classId, request.title(), null, courseName,
                        request.awardDate(), null), rootTenantId, branchId);
                items.add(new IssuedItem(issued.studentId(), issued.studentName(), issued.id(), issued.verificationCode()));
            } catch (RuntimeException ex) {
                failures.add(new IssueFailure(enrollment.getStudentId(), ex.getMessage()));
            }
        }
        return new BulkIssueResult(classId, items.size(), alreadyCertified, notCompleted, items, failures);
    }

    @Override
    @Transactional(readOnly = true)
    public CertificateVerification verify(String code) {
        String normalized = normalizeCode(code);
        CertificateStudent cert = normalized == null ? null
                : certificateRepository.findByVerificationCode(normalized).orElse(null);
        if (cert == null) return new CertificateVerification(false, null, null, null, null, null);
        Student student = cert.getStudent();
        String issuer = student == null || student.getRootTenantId() == null ? null
                : partnerRepository.findById(student.getRootTenantId()).map(p -> p.getName()).orElse(null);
        return new CertificateVerification(true, cert.getRecipientName(), cert.getCourseName(), cert.getClassName(),
                cert.getAwardDate(), issuer);
    }

    private String newVerificationCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(14);
            for (int i = 0; i < 12; i++) {
                if (i > 0 && i % 4 == 0) sb.append('-');
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            if (!certificateRepository.existsByVerificationCode(code)) return code;
        }
        throw new IllegalStateException("Could not generate a unique certificate code.");
    }

    /** Chấp nhận mã gõ thường, có / không dấu gạch; trả null nếu sai độ dài hoặc có ký tự ngoài bảng chữ. */
    static String normalizeCode(String raw) {
        if (raw == null) return null;
        String compact = raw.replace("-", "").replace(" ", "").toUpperCase(java.util.Locale.ROOT);
        if (compact.length() != 12) return null;
        for (char c : compact.toCharArray()) if (CODE_ALPHABET.indexOf(c) < 0) return null;
        return compact.substring(0, 4) + "-" + compact.substring(4, 8) + "-" + compact.substring(8);
    }

    /** Báo phụ huynh có tài khoản; lỗi gửi không được làm hỏng việc cấp. */
    private void notifyParent(Student student, CertificateStudent cert) {
        try {
            if (student.getParentId() == null || student.getRootTenantId() == null) return;
            var parent = parentRepository.findById(student.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;
            String lang = tenantLanguageService.uiLangFor(student.getRootTenantId());
            String what = cert.getCourseName() != null && !cert.getCourseName().isBlank() ? cert.getCourseName()
                    : (cert.getClassName() != null ? cert.getClassName() : "");
            notificationService.notifyParentUser(student.getRootTenantId(), parent.getUserId(),
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                            com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.CERTIFICATE_ISSUED_TITLE),
                    com.moovpark.moovparkbackend.utils.ParentNotificationI18n.t(lang,
                            com.moovpark.moovparkbackend.utils.ParentNotificationI18n.Key.CERTIFICATE_ISSUED_BODY,
                            what, cert.getVerificationCode()),
                    null);
        } catch (Exception ex) {
            log.warn("Certificate notification failed (student {}): {}", student.getId(), ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getCertifiedStudentIdsForClass(Integer classId) {
        if (classId == null) return List.of();
        return certificateRepository.findCertifiedStudentIdsByClass(classId);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] renderCertificatePdf(Integer id) {
        CertificateStudent cert = findOrThrow(id);
        if (cert.getTemplateId() == null) {
            throw new IllegalStateException("Certificate " + id + " is a manual upload — no PDF to generate");
        }
        Student student = cert.getStudent();
        Integer rootTenantId = student != null ? student.getRootTenantId() : null;
        var template = templateService.getTemplateDetail(cert.getTemplateId(), rootTenantId);
        // Ưu tiên snapshot tên lúc cấp; fallback tên hiện tại của HS.
        String name = cert.getRecipientName() != null ? cert.getRecipientName()
                : (student != null ? student.getFullName() : "—");
        String code = cert.getVerificationCode();
        String verifyUrl = code == null ? null
                : backendPublicBaseUrl.replaceAll("/+$", "") + "/api/public/certificates/verify/" + code + "/view";
        return pdfService.renderCertificate(template, name, cert.getClassName(),
                cert.getCourseName(), cert.getAwardDate(), verifyUrl, code);
    }

    @Override
    @Transactional
    public void deleteCertificate(Integer id, Integer rootTenantId, Integer branchId) {
        if (branchId != null) {
            delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_CERTIFICATES);
            if (!certificateRepository.existsInZone(id, branchId)) {
                throw new ResourceNotFoundException("Certificate not found for ID: " + id);
            }
        }
        CertificateStudent cert = findOrThrow(id);
        if (branchId == null && (cert.getStudent() == null
                || !Objects.equals(cert.getStudent().getRootTenantId(), rootTenantId))) {
            throw new ResourceNotFoundException("Certificate not found for ID: " + id);
        }
        // Generated cert (template) không có file ảnh → bỏ qua xoá file.
        if (cert.getImage() != null && !cert.getImage().isBlank()) {
            fileService.deleteFile(cert.getImage());
        }
        certificateRepository.delete(cert);
    }

    private CertificateStudent findOrThrow(Integer id) {
        return certificateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Certificate not found for ID: " + id));
    }

    private CertificateStudentResponse toResponse(CertificateStudent cert) {
        Student student = cert.getStudent();
        Parent parent = student != null ? student.getParent() : null;

        StudentInfo studentInfo = student != null
                ? new StudentInfo(
                        student.getId(), student.getFullName(), student.getDateOfBirth(),
                        student.getStatus(),
                        parent != null ? parent.getFullName() : null,
                        parent != null ? parent.getPhone() : null)
                : null;

        return new CertificateStudentResponse(
                cert.getId(), cert.getTitle(), cert.getImage(),
                cert.getTemplateId(), cert.getClassName(), cert.getCourseName(), cert.getAwardDate(),
                studentInfo, cert.getCreatedAt()
        );
    }

    private CertificateStudentDetail toDetail(CertificateStudent cert) {
        return toDetail(cert, cert.getStudent());
    }

    private CertificateStudentDetail toDetail(CertificateStudent cert, Student student) {
        return new CertificateStudentDetail(
                cert.getId(), cert.getTitle(), cert.getImage(),
                cert.getTemplateId(), cert.getClassName(), cert.getCourseName(), cert.getAwardDate(),
                cert.getStudentId(),
                student != null ? student.getFullName() : null,
                cert.getCreatedAt(), cert.getUpdatedAt(), cert.getVerificationCode()
        );
    }
}
