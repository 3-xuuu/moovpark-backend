package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Certificate module (Student Certificates + Templates).
 */
public class CertificateResponses {

    /** Danh sách certificate với thông tin student + parent. */
    public record CertificateStudentResponse(
            Integer id,
            String title,
            String image,
            // GENERATED (V20260604): templateId != null → render PDF từ mẫu; image null.
            Integer templateId,
            String className,
            String courseName,
            LocalDate awardDate,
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
            Integer templateId,
            String className,
            String courseName,
            LocalDate awardDate,
            Integer studentId,
            String studentName,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            /** Mã tra cứu công khai; null với chứng chỉ upload tay hoặc cấp trước V64. */
            String verificationCode
    ) {}

    /** Kết quả cấp hàng loạt cho một lớp (L4): chỉ học viên đã chốt COMPLETED và chưa có chứng chỉ của lớp. */
    public record BulkIssueResult(Integer classId, int issued, int alreadyCertified, int notCompleted,
                                  List<IssuedItem> items, List<IssueFailure> failures) {}

    public record IssuedItem(Integer studentId, String studentName, Integer certificateId, String verificationCode) {}

    public record IssueFailure(Integer studentId, String message) {}

    /** Thông tin công khai của một chứng chỉ khi tra cứu theo mã — cố ý không có id nội bộ, ngày sinh hay phụ huynh. */
    public record CertificateVerification(boolean valid, String recipientName, String courseName, String className,
                                          LocalDate awardDate, String issuer) {}

    // ==================== CERTIFICATE TEMPLATES ====================

    /** Tóm tắt mẫu chứng chỉ — list trong tab quản lý. */
    public record CertificateTemplateResponse(
            Integer id,
            String name,
            String status,
            String orientation,
            String headingText,
            /**
             * Branch delegation (P4): caller có quyền sửa/xoá mẫu này không.
             * true = mẫu thuộc scope caller; false = mẫu trung tâm "inherited"
             * (zone chỉ dùng làm fallback, không sửa) → FE ẩn Edit/Delete.
             */
            boolean editable,
            LocalDateTime createdAt
    ) {}

    /** Chi tiết mẫu chứng chỉ — đổ vào builder + render PDF. */
    public record CertificateTemplateDetail(
            Integer id,
            String name,
            String status,
            String orientation,
            String pageSize,
            String primaryColor,
            String accentColor,
            String borderStyle,
            String backgroundImageUrl,
            String logoUrl,
            String sealImageUrl,
            String headingText,
            String subheadingText,
            String bodyText,
            String footerText,
            String signature1Name,
            String signature1Title,
            String signature1ImageUrl,
            String signature2Name,
            String signature2Title,
            String signature2ImageUrl,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
