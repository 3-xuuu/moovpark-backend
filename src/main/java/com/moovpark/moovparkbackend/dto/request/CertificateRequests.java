package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Request DTOs cho Certificate module (template builder + issue).
 */
public class CertificateRequests {

    // ==================== CERTIFICATE TEMPLATES ====================

    /**
     * Save (create+update) mẫu chứng chỉ — builder gửi full snapshot branding.
     * Dùng chung create/update giống {@code SaveReportTemplateRequest}.
     */
    public record SaveCertificateTemplateRequest(
            @NotBlank(message = "Template name is required") String name,
            String status,            // DRAFT | PUBLISHED
            // layout
            String orientation,       // LANDSCAPE | PORTRAIT
            String pageSize,          // A4 | LETTER
            // theme
            String primaryColor,
            String accentColor,
            String borderStyle,       // CLASSIC | MODERN | PLAIN
            String backgroundImageUrl,
            String logoUrl,
            String sealImageUrl,
            // content
            String headingText,
            String subheadingText,
            String bodyText,
            String footerText,
            // signatures
            String signature1Name,
            String signature1Title,
            String signature1ImageUrl,
            String signature2Name,
            String signature2Title,
            String signature2ImageUrl
    ) {}

    // ==================== ISSUE CERTIFICATE ====================

    /**
     * Cấp chứng chỉ GENERATED cho 1 học sinh theo mẫu. className/courseName tuỳ
     * chọn (admin có thể tự nhập hoặc lấy từ lớp). awardDate null → BE dùng hôm nay.
     */
    public record IssueCertificateRequest(
            @NotNull(message = "Student ID is required") Integer studentId,
            @NotNull(message = "Template ID is required") Integer templateId,
            // Lớp được cấp (optional). Có classId → chặn cấp trùng cùng HS+lớp +
            // tự lấy tên lớp làm className nếu FE không gửi.
            Integer classId,
            String title,
            String className,
            String courseName,
            LocalDate awardDate,
            // Bắt buộc khi học viên đã được kết luận NOT_COMPLETED ở lớp này: lý do ghi đè, lưu cùng chứng chỉ.
            String overrideReason
    ) {}

    /** Cấp hàng loạt cho học viên đã hoàn thành khoá của một lớp. {@code courseName} null → lấy tên khoá của lớp. */
    public record BulkIssueRequest(
            @NotNull(message = "Template ID is required") Integer templateId,
            String title,
            String courseName,
            LocalDate awardDate
    ) {}
}
