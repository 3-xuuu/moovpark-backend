package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CertificateStudent;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.CertificateStudentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.CertificateService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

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
    private final FileService fileService;
    private final PlanQuotaValidator quotaValidator;

    @Override
    @Transactional(readOnly = true)
    public List<CertificateStudentResponse> getCertificateStudents(Integer partnerId) {
        return certificateRepository.findWithStudentDetailsByPartnerId(partnerId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CertificateStudentResponse> searchCertificateStudents(Integer partnerId, String keyword) {
        return certificateRepository.searchByPartnerAndKeyword(partnerId, keyword).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Paginated certificate list — 2-query pattern (JOIN FETCH student+parent gây multiplication).
     */
    @Override
    @Transactional(readOnly = true)
    public Page<CertificateStudentResponse> pageCertificateStudents(Integer partnerId, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();
        Page<Integer> idPage = certificateRepository.pageCertificateIdsByPartner(partnerId, normalizedSearch, pageable);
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
        Student student = cert.getStudent();
        return new CertificateStudentDetail(
                cert.getId(), cert.getTitle(), cert.getImage(),
                cert.getStudentId(),
                student != null ? student.getFullName() : null,
                cert.getCreatedAt(), cert.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public CertificateStudentDetail createCertificate(Integer studentId, String title, MultipartFile imageFile) {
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

        // receiving a certificate means the student has completed the program.
        student.setStatus(StudentStatus.FINISH);
        studentRepository.save(student);

        return new CertificateStudentDetail(
                cert.getId(), cert.getTitle(), cert.getImage(),
                studentId, student.getFullName(),
                cert.getCreatedAt(), cert.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public void deleteCertificate(Integer id) {
        CertificateStudent cert = findOrThrow(id);
        fileService.deleteFile(cert.getImage());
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
                studentInfo, cert.getCreatedAt()
        );
    }
}
