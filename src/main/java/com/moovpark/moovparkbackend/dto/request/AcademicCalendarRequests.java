package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.models.enums.ReleaseMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Lịch học vụ: năm học, loại kỳ, kỳ (docs/HOC_BA_DIEN_TU_PLAN.md H1). */
public final class AcademicCalendarRequests {

    private AcademicCalendarRequests() {}

    /** {@code name}: nhãn theo ngôn ngữ ({@code {"vi": "...", "en": "..."}}), ít nhất một ngôn ngữ. */
    public record YearRequest(
            @NotEmpty Map<String, String> name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate
    ) {}

    /** {@code code} chỉ chữ, số, gạch dưới và gạch ngang để biểu thức ở H2 tham chiếu được. */
    public record PeriodTypeRequest(
            @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
            @NotEmpty Map<String, String> label,
            Integer sortOrder
    ) {}

    /**
     * {@code yearId} null cho kỳ không thuộc năm học nào; {@code parentId} null cho kỳ gốc. Kỳ con phải nằm trong ngày
     * của kỳ cha, kỳ trong năm phải nằm trong ngày của năm.
     */
    public record PeriodRequest(
            Integer yearId,
            Integer parentId,
            @NotNull Integer periodTypeId,
            @NotEmpty Map<String, String> name,
            @NotNull LocalDate startDate,
            @NotNull LocalDate endDate,
            LocalDateTime gradingDueAt,
            LocalDateTime releaseAt,
            /** Số bước duyệt phiếu 0–3; null = 1 khi tạo, giữ nguyên khi sửa. Chỉ đổi được khi kỳ còn OPEN. */
            @Min(0) @Max(3) Integer approvalSteps,
            /** Null = ON_APPROVE khi tạo, giữ nguyên khi sửa. Chỉ đổi được khi kỳ còn OPEN. */
            ReleaseMode releaseMode
    ) {}

    /** Đổi trạng thái kỳ. {@code reason} bắt buộc khi mở khoá kỳ đã khoá. */
    public record PeriodStatusRequest(
            @NotNull PeriodStatus status,
            @Size(max = 500) String reason,
            /**
             * Khoá kỳ khi còn phiếu chưa duyệt: true = đánh dấu các phiếu đó "không phát hành" rồi khoá; null / false =
             * từ chối khoá (409) cho tới khi duyệt hết.
             */
            Boolean markUnfinishedNotReleased
    ) {}

    public record PeriodClassesRequest(@NotEmpty List<Integer> classIds) {}

    /** Chọn tay khung đánh giá của một lớp trong kỳ; null = bỏ khung (chấm theo mẫu cũ). */
    public record ClassFrameworkRequest(Integer frameworkId) {}

    /** Giáo viên môn của lớp trong kỳ: thay toàn bộ. Môn không có dòng (hoặc teacherId null) do giáo viên chủ nhiệm chấm. */
    public record GraderAssignmentsRequest(@jakarta.validation.constraints.NotNull java.util.List<GraderAssignment> assignments) {}

    public record GraderAssignment(@jakarta.validation.constraints.NotBlank String itemCode, Integer teacherId) {}
}
