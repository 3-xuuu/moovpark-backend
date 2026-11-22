package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.dto.request.ReportRequests.SectionScore;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.moovpark.moovparkbackend.services.storage.SignedFileUrl;

/**
 * Response DTOs cho Report & ReportTemplate modules.
 */
public class ReportResponses {

    // ==================== REPORT TEMPLATES ====================

    public record ReportTemplateResponse(
            Integer id,
            String title,
            String description,
            Integer courseId,
            String courseName,
            /**
             * Branch delegation (P4): caller có quyền sửa/xoá mẫu này không.
             * false = mẫu trung tâm "inherited" (zone dùng fallback, không sửa).
             */
            boolean editable,
            LocalDateTime createdAt
    ) {}

    // ===== Structured template detail (V20260602) — cho builder + PDF render =====

    public record ReportTemplateDetail(
            Integer id,
            String title,
            String description,
            Integer courseId,
            String courseName,
            Integer programId,
            String level,
            String term,
            String introText,
            String levelIntroText,
            String trainerNotesLabel,
            String status,
            // branding
            String logoUrl,
            String orientation,
            String pageSize,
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
            List<SectionResponse> sections,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record SectionResponse(
            Integer id,
            String heading,
            String skillKey,
            Integer sortOrder,
            List<CriterionResponse> criteria
    ) {}

    public record CriterionResponse(
            Integer id,
            String label,
            String ratingType,
            Integer sortOrder
    ) {}

    // ==================== REPORTS ====================

    // WHY tra ca sessionDate + createdAt: FE can phan biet "ngay buoi hoc"
    // (business) vs "ngay tao record" (audit). Legacy report co sessionDate=null
    // → FE fallback hien createdAt.
    public record ReportSummary(
            Integer id,
            String studentName,
            String teacherName,
            String className,
            String programName,
            String comment,
            @SignedFileUrl String fileUrl,
            LocalDate sessionDate,
            LocalDateTime createdAt,
            String status,
            boolean aiDraftUsed,
            java.math.BigDecimal aiDraftEditRatio,
            LocalDateTime approvedAt,
            Integer approvedByUserId
    ) {}

    public record ReportDetail(
            Integer id,
            Integer classId,
            String className,
            Integer programId,
            String programName,
            Integer studentId,
            String studentName,
            Integer teacherId,
            String teacherName,
            Integer reportTemplateId,
            String level,
            String periodType,
            String term,
            String comment,
            @SignedFileUrl String fileUrl,
            List<ReportDetailInfo> results,
            LocalDate sessionDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String status,
            boolean aiDraftUsed,
            java.math.BigDecimal aiDraftEditRatio,
            LocalDateTime approvedAt,
            Integer approvedByUserId,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps,
            /**
             * Điểm 0–1 mỗi section, tính lại từ `results` + template — cùng công thức nháp AI
             * (ReportAiDraftSupport). FE vẽ radar. Không phụ thuộc AI: template bị xoá hoặc
             * report free-text (không template) → rỗng, FE fallback bảng thường.
             */
            List<SectionScore> sectionScores,
            /**
             * Điểm section của report gần nhất TRƯỚC report này (cùng HS, cùng tenant) — FE
             * overlay 2 series "kỳ trước vs kỳ này". Ghép theo TÊN section; report trước dùng
             * template khác/không còn section trùng tên thì phần đó chỉ không overlay được,
             * không lỗi. Rỗng = chưa có report trước hoặc report trước không có results.
             */
            List<SectionScore> sectionScoresPrevious
    ) {}
}
