package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTOs cho Certificate module (Student Certificates).
 */
public class CertificateResponses {

    /** Danh sách certificate với thông tin student + parent. */
    public record CertificateStudentResponse(
            Integer id,
            String title,
            String image,
            StudentInfo student,
            LocalDateTime createdAt
    ) {}

    /** Student info nhúng trong certificate response. */
    public record StudentInfo(
            Integer id,
            String fullName,
            LocalDate dateOfBirth,
            String status,
            String parentName,
            String parentPhone
    ) {}

    /** Chi tiết certificate. */
    public record CertificateStudentDetail(
            Integer id,
            String title,
            String image,
            Integer studentId,
            String studentName,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
