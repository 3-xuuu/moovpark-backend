package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import java.math.BigDecimal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Phiếu kỳ — học bạ (docs/HOC_BA_DIEN_TU_PLAN.md H1). */
public final class PeriodReportRequests {

    private PeriodReportRequests() {}

    /**
     * Một lần chấm theo khung đánh giá. Client chỉ gửi điểm / mức nhập; điểm tổng, xếp loại BE tính (luật 9).
     * {@code seq} null = tự đánh số theo thứ tự gửi trong cùng mục + cột.
     */
    public record EntryRequest(
            @NotBlank String item,
            String component,
            Integer seq,
            BigDecimal score,
            String level,
            BigDecimal weight
    ) {}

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
            List<String> aiNextSteps,
            /** Điểm theo khung đánh giá của lớp trong kỳ. Null = không đổi. */
            List<EntryRequest> entries,
            /** Nhận xét theo môn (mã mục cấp 1 → chữ); chỉ ghi được môn mình chấm. Null = không đổi. */
            java.util.Map<String, String> subjectComments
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
            List<String> aiNextSteps,
            /** Thay TOÀN BỘ điểm đã nhập bằng danh sách này. Null = không đổi. */
            List<EntryRequest> entries,
            /** Thay TOÀN BỘ giá trị trường tuỳ biến (mã → giá trị). Null = không đổi. */
            java.util.Map<String, Object> customFields,
            /** Nhận xét theo môn (mã mục cấp 1 → chữ); chữ rỗng xoá nhận xét. Chỉ ghi được môn mình chấm. Null = không đổi. */
            java.util.Map<String, String> subjectComments
    ) {}

    /** Một dòng lưu từ lưới chấm cả lớp. {@code entries} thay toàn bộ điểm của học viên; null = giữ nguyên. */
    public record GridRowInput(
            @NotNull Integer studentId,
            String comment,
            List<EntryRequest> entries,
            /** Nháp Moov AI nguyên văn của dòng này (nếu nhận xét do AI soạn) — để BE đo giáo viên sửa bao nhiêu. */
            String aiDraftComment,
            List<String> aiStrengths,
            List<String> aiImprovements,
            List<String> aiNextSteps,
            /** Nhận xét theo môn của dòng này (mã mục cấp 1 → chữ). Null = không đổi. */
            java.util.Map<String, String> subjectComments
    ) {}

    public record GridSaveRequest(@NotEmpty List<GridRowInput> rows) {}

    /** Nộp cả lớp: {@code studentIds} null = mọi phiếu đang sửa được của lớp. */
    public record GridSubmitRequest(List<Integer> studentIds,
                                    /** Chữ ký tay dùng chung cho mọi phiếu nộp trong lượt này (tuỳ chọn). */
                                    com.moovpark.moovparkbackend.assessment.SignatureInk signature) {}

    /** Nộp / duyệt một phiếu: nét ký tay của người ký (tuỳ chọn, client mới luôn gửi). */
    public record SignRequest(com.moovpark.moovparkbackend.assessment.SignatureInk signature) {}

    /** Trả lại / mở đính chính: bắt buộc lý do để giáo viên biết sửa gì và để lại dấu vết. */
    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}

    public record StudentIdsRequest(@NotEmpty List<Integer> studentIds) {}
}
