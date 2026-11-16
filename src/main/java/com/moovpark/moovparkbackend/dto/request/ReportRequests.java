package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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
            List<@Valid SectionInput> sections
    ) {}

    public record SectionInput(
            @NotBlank(message = "Section heading is required") String heading,
            /** Canonical skill key; null cho section chưa map. */
            String skillKey,
            Integer sortOrder,
            List<@Valid CriterionInput> criteria
    ) {}

    public record CriterionInput(
            @NotBlank(message = "Criterion label is required") String label,
            String ratingType,      // CHECK | STARS | SCALE_1_5 | TEXT
            Integer sortOrder
    ) {}

    /** Batch gán/xóa canonical skill key mà không rebuild toàn bộ template. */
    public record UpdateSectionSkillMappingsRequest(
            @NotEmpty List<@Valid SectionSkillMappingInput> mappings
    ) {}

    public record SectionSkillMappingInput(
            @NotNull Integer sectionId,
            /** null/blank = bỏ mapping. */
            String skillKey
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
            LocalDate sessionDate,
            /** Nháp comment Moov AI đã sinh (nguyên văn) — để BE đo GV sửa bao nhiêu. Null = không dùng AI. */
            String aiDraftComment,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps
    ) {}

    public record UpdateReportRequest(
            Integer reportTemplateId,
            String level,
            String periodType,
            String term,
            String comment,
            List<ReportDetailInfo> results,
            LocalDate sessionDate,
            String aiDraftComment,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps
    ) {}

    /** Admin review workflow. Supported values: PENDING, APPROVED. */
    public record ReportApprovalRequest(
            @NotBlank(message = "Status is required") String status
    ) {}

    /** Xin nháp AI cho report đang soạn (plan AI_SERVICE §7). results = giá trị GV đã chấm trên form. */
    public record AiDraftRequest(
            @NotNull Integer studentId,
            @NotNull Integer classId,
            Integer reportTemplateId,
            String level,
            /** SESSION = đúng ngày sessionDate. TERM = tổng hợp theo {@code periodId} (nháp cho phiếu kỳ). */
            String periodType,
            String term,
            LocalDate sessionDate,
            /** Kỳ của phiếu kỳ đang soạn: cho phép lấy khoảng thời gian + "kỳ trước" đúng kỳ, đúng chương trình. */
            Integer periodId,
            List<ReportDetailInfo> results,
            @jakarta.validation.constraints.Size(max = 2000) String teacherNotes,
            /** vi/en/… — null → sourceLang của tenant. */
            String lang
    ) {}

    public record AiDraftResponse(
            String comment,
            List<String> strengths,
            List<String> improvements,
            List<String> nextSteps,
            List<SectionScore> sectionScores,
            /** Điểm section của report gần nhất trước đó (cùng HS) — FE overlay radar 2 kỳ. Rỗng = chưa có report trước. */
            List<SectionScore> sectionScoresPrevious
    ) {}

    /** Điểm 0–1 theo section — BE tính, FE vẽ radar. */
    public record SectionScore(String section, double score) {}
}
