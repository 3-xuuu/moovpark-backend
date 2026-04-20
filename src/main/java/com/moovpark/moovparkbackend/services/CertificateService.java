package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CertificateService {

    List<CertificateStudentResponse> getCertificateStudents(Integer partnerId);

    List<CertificateStudentResponse> searchCertificateStudents(Integer partnerId, String keyword);

    /**
     * [APP] Lấy certificates của nhiều student — dùng cho Parent xem certificate các con.
     */
    List<CertificateStudentResponse> getCertificatesByStudentIds(List<Integer> studentIds);

    CertificateStudentDetail getCertificateDetail(Integer id);

    /**
     * WHY: .NET CreateCertificate uploads image (5MB, jpg/png) and
     * automatically updates student status to "Finish" upon certificate creation.
     */
    CertificateStudentDetail createCertificate(Integer studentId, String title, MultipartFile imageFile);

    void deleteCertificate(Integer id);
}
