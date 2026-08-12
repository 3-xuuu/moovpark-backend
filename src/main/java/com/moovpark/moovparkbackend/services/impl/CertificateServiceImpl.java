package com.moovpark.moovparkbackend.services.impl;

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

        String imageUrl = fileService.saveImageFile(imageFile, "certificates", MAX_CERT_IMAGE_SIZE);

        CertificateStudent cert = CertificateStudent.builder()
                .studentId(studentId)
                .title(title)
                .image(imageUrl)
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

        CertificateStudent cert = CertificateStudent.builder()
                .studentId(request.studentId())
                .title(request.title())
                .templateId(request.templateId())
                .recipientName(student.getFullName())   // snapshot tên lúc cấp
                .classId(request.classId())
                .className(className)
                .courseName(request.courseName())
                .awardDate(request.awardDate() != null ? request.awardDate() : LocalDate.now())
                .build();
        certificateRepository.save(cert);

        // KHÔNG đổi student.status (xem note ở createCertificate).
        return toDetail(cert, student);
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
        return pdfService.renderCertificate(template, name, cert.getClassName(),
                cert.getCourseName(), cert.getAwardDate());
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
                cert.getCreatedAt(), cert.getUpdatedAt()
        );
    }
}
