package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Phiếu kỳ — học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H1). */
public final class PeriodReportRequests {

    private PeriodReportRequests() {}

    /**
     * Tạo phiếu nháp. Client KHÔNG gửi chương trình, trạng thái, điểm tổng: chương trình suy từ lớp → khoá, trạng thái
     * do vòng đời quyết định, điểm do BE tính.
     */
    public record CreatePeriodReportRequest(
            @NotNull Integer periodId,
            @NotNull Integer classId,
            @NotNull Integer studentId,
            Integer teacherId,
            Integer reportTemplateId,
            String level,
            String comment,
            List<ReportDetailInfo> results,
            /** Nháp Moov AI nguyên văn — để BE đo giáo viên sửa bao nhiêu. Null = không dùng AI. */
            String aiDraftComment,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps
    ) {}

    /** Sửa nội dung (chỉ phiếu DRAFT / RETURNED). Trường null = giữ nguyên. */
    public record UpdatePeriodReportRequest(
            Integer reportTemplateId,
            String level,
            String comment,
            List<ReportDetailInfo> results,
            String aiDraftComment,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps
    ) {}

    /** Trả lại / mở đính chính: bắt buộc lý do để giáo viên biết sửa gì và để lại dấu vết. */
    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}

    public record StudentIdsRequest(@NotEmpty List<Integer> studentIds) {}
}
