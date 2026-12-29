package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.request.PeriodReportRequests.EntryRequest;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Tuyển sinh có lịch: kiểm tra đầu vào và học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3). */
public final class AdmissionRequests {

    private AdmissionRequests() {}

    public record SchedulePlacementTestRequest(
            @NotNull LocalDateTime scheduledAt,
            /** Khoá bài test nhắm tới; null = test chung. */
            Integer courseId,
            /** Khung đánh giá dùng để chấm; null = nhập điểm / mức tự do. */
            Integer frameworkId,
            Integer examinerStaffId,
            Integer examinerTeacherId
    ) {}

    public record RescheduleRequest(@NotNull LocalDateTime scheduledAt) {}

    /** Chứng chỉ ngoài nộp thay bài test. */
    public record ExternalCertificateRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 60) String score,
            LocalDate issuedOn
    ) {}

    /**
     * Kết quả kiểm tra đầu vào. Có khung thì gửi {@code entries} (BE kiểm và tính), không thì gửi {@code score} / {@code level}.
     * Phải có ít nhất một trong: điểm, mức, điểm theo khung, chứng chỉ ngoài.
     */
    public record PlacementResultRequest(
            @jakarta.validation.constraints.PositiveOrZero BigDecimal score,
            @Size(max = 100) String level,
            @Size(max = 4000) String notes,
            @Valid List<EntryRequest> entries,
            @Valid ExternalCertificateRequest certificate,
            Integer recommendedCourseId,
            /** Hạn dùng kết quả để xếp lớp; null = mặc định theo cấu hình (180 ngày). */
            LocalDate validUntil
    ) {}

    public record BookTrialRequest(@NotNull Integer scheduleId) {}

    /** Đặt học thử công khai từ website / chat: tạo lead mới nếu chưa có. */
    public record PublicTrialBookingRequest(
            @NotBlank @Size(max = 200) String parentName,
            @Size(max = 40) String parentPhone,
            @Email @Size(max = 200) String parentEmail,
            @Size(max = 200) String childName,
            @NotNull Integer scheduleId,
            @Size(max = 1000) String note,
            /** Honeypot: người thật không bao giờ điền. */
            String website,
            /** Token xác minh người thật; không bao giờ lưu hay log. */
            @Size(max = 2048) String botToken
    ) {}

    /** Điểm danh buổi học thử: chỉ ATTENDED hoặc NO_SHOW. */
    public record TrialAttendanceRequest(@NotNull TrialBookingStatus status) {}

    public record TrialFeedbackRequest(
            @NotBlank @Size(max = 4000) String feedback,
            Integer recommendedCourseId
    ) {}

    public record TrialAllowedRequest(boolean allowTrial) {}
}
