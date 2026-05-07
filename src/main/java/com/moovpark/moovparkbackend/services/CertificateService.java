package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CertificateService {

    /** @deprecated Use {@link #pageCertificateStudents}. */
    @Deprecated
    List<CertificateStudentResponse> getCertificateStudents(Integer partnerId);

    /** Paginated + searchable (search ten student hoac certificate title). */
    Page<CertificateStudentResponse> pageCertificateStudents(Integer partnerId, String search, Pageable pageable);

    /** @deprecated Use {@link #pageCertificateStudents} với search param. */
    @Deprecated
    List<CertificateStudentResponse> searchCertificateStudents(Integer partnerId, String keyword);

    /**
     * [APP] Lấy certificates của nhiều student — dùng cho Parent xem certificate các con.
     */
    List<CertificateStudentResponse> getCertificatesByStudentIds(List<Integer> studentIds);

    CertificateStudentDetail getCertificateDetail(Integer id);

    /**
     * WHY: CreateCertificate uploads image (10MB, jpg/png) and
     * automatically updates student status to "Finish" upon certificate creation.
     */
    CertificateStudentDetail createCertificate(Integer studentId, String title, MultipartFile imageFile);

    void deleteCertificate(Integer id);
}
