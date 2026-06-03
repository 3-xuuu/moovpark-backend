package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/**
 * Request DTOs cho Report & ReportTemplate modules.
 */
public class ReportRequests {

    // ==================== REPORT TEMPLATES ====================

    public record CreateReportTemplateRequest(
            @NotBlank(message = "Title is required")
            String title,
            String description,
            Integer courseId
    ) {}

    public record UpdateReportTemplateRequest(
            @NotBlank(message = "Title is required")
            String title,
            String description
    ) {}

    // ===== Structured template (V20260602) — builder gửi cả cây 1 lần =====

    /**
     * Save (create+update) template có cấu trúc + branding. Dùng chung cho cả
     * tạo mới lẫn cập nhật: builder luôn gửi full snapshot, service replace
     * toàn bộ sections/criteria (orphanRemoval dọn cái bị xoá).
     *
     * <p>WHY 1 request thay cho per-row endpoints: builder kéo-thả thao tác
     * nhiều dòng cùng lúc; gửi nguyên cây = atomic, tránh state nửa vời.</p>
     */
    public record SaveReportTemplateRequest(
            @NotBlank(message = "Title is required") String title,
            String description,
            Integer courseId,
            Integer programId,
            String level,
            String term,
            String introText,
            String levelIntroText,
            String trainerNotesLabel,
            String status,          // DRAFT | PUBLISHED
            // branding
            String logoUrl,
            String orientation,     // PORTRAIT | LANDSCAPE
            String pageSize,        // A4 | LETTER
            String primaryColor,
            String headerText,
            String footerText,
            // Branding extras (V20260603)
            String footerLogoUrl,
            String websiteUrl,
            String facebookUrl,
            String instagramUrl,
            // Ảnh minh hoạ (mascot)
            String illustration1Url,
            String illustration2Url,
            List<SectionInput> sections
    ) {}

    public record SectionInput(
            @NotBlank(message = "Section heading is required") String heading,
            Integer sortOrder,
            List<CriterionInput> criteria
    ) {}

    public record CriterionInput(
            @NotBlank(message = "Criterion label is required") String label,
            String ratingType,      // CHECK | STARS | SCALE_1_5 | TEXT
            Integer sortOrder
    ) {}

    // ==================== REPORTS ====================

    // WHY sessionDate optional: legacy clients chua gui field → fallback null →
    // UI fallback hien createdAt. Khi nullable o DB layer, không enforce
    // @NotNull o DTO de tránh break wire-compat.
    public record CreateReportRequest(
            @NotNull(message = "Student ID is required")
            Integer studentId,
            @NotNull(message = "Class ID is required")
            Integer classId,
            Integer programId,
            Integer teacherId,
            // Template document mà report điền theo (Phase 2). Null = report free-text legacy.
            Integer reportTemplateId,
            // Cấp độ học viên (K2/N1...) — nhập theo từng report, không cố định ở template.
            String level,
            // TERM (tổng kết kỳ) | SESSION (theo buổi). Mặc định TERM.
            String periodType,
            String term,
            String comment,
            List<ReportDetailInfo> results,
            LocalDate sessionDate
    ) {}

    public record UpdateReportRequest(
            Integer reportTemplateId,
            String level,
            String periodType,
            String term,
            String comment,
            List<ReportDetailInfo> results,
            LocalDate sessionDate
    ) {}
}
