package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.*;
import com.moovpark.moovparkbackend.services.CertificateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * CertificateController — Quản lý chứng chỉ học sinh (Student Certificates).
 * WHY: Tách từ .NET PartnerController — tạo certificate tự động cập nhật student status = "Finish".
 */
@RestController
@RequestMapping("/api/certificates")
@RequiredArgsConstructor
@Tag(name = "Certificates", description = "Student Certificate Management")
public class CertificateController {

    private final CertificateService certificateService;

    @Operation(summary = "List all student certificates for a partner")
    @GetMapping
    public ResponseEntity<List<CertificateStudentResponse>> getCertificateStudents(
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(certificateService.getCertificateStudents(partnerId));
    }

    @Operation(summary = "Search certificates by student name")
    @GetMapping("/search")
    public ResponseEntity<List<CertificateStudentResponse>> searchCertificates(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(certificateService.searchCertificateStudents(partnerId, keyword));
    }

    @Operation(summary = "Get certificate details")
    @GetMapping("/{id}")
    public ResponseEntity<CertificateStudentDetail> getCertificateDetail(@PathVariable Integer id) {
        return ResponseEntity.ok(certificateService.getCertificateDetail(id));
    }

    @Operation(summary = "Create a certificate for a student (uploads image, sets status to Finish)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CertificateStudentDetail> createCertificate(
            @RequestParam Integer studentId,
            @RequestParam(required = false) String title,
            @RequestPart("image") MultipartFile imageFile) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(certificateService.createCertificate(studentId, title, imageFile));
    }

    @Operation(summary = "Delete a certificate and its image file")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCertificate(@PathVariable Integer id) {
        certificateService.deleteCertificate(id);
    }
}
