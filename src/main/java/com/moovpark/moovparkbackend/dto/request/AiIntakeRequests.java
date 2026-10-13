package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import java.util.List;
import java.time.LocalDateTime;

/**
 * Payload moovpark-ai-service gửi sang (server-to-server, gate {@code X-AI-Service-Key}).
 * Trần {@code @Size} khớp cột {@code leads} — xem {@link LeadRequests}.
 */
public class AiIntakeRequests {

    /**
     * Tool {@code create_lead}: có SĐT hoặc email là bàn giao ngay, tên phụ huynh tuỳ chọn
     * (thiếu → BE điền "Khách chat AI"). Không nhận tên/ngày sinh trẻ — chỉ tuổi.
     */
    public record AiLeadRequest(
            @NotNull Integer partnerId,
            @NotBlank String chatId,
            Integer leadId,
            @Size(max = 255) String parentName,
            @Size(max = 50) String parentPhone,
            @Email @Size(max = 255) String parentEmail,
            @Min(0) @Max(30) Integer childAge,
            @Valid @Size(max = 10) List<AiChildRequest> children,
            @Size(max = 255) String interests,
            @Size(max = 255) String area,
            @Size(max = 50) String preferredVisitDate,
            /** Tóm tắt hội thoại 3–5 dòng do LLM sinh — vào {@code note}. */
            @NotBlank @Size(max = 2_000) String summary,
            /** HOT | WARM | COLD — LLM đánh giá; prefix note để SALES ưu tiên. */
            @Size(max = 10) String intent
    ) {
        @AssertTrue(message = "parentPhone or parentEmail is required")
        public boolean isContactPresent() {
            return (parentPhone != null && !parentPhone.isBlank())
                    || (parentEmail != null && !parentEmail.isBlank());
        }
    }

    public record AiChildRequest(
            @Min(0) @Max(30) Integer age,
            @Size(max = 255) String interest
    ) {}

    public record AiLeadResponse(Integer leadId, boolean updated) {}

    /**
     * Tool {@code book_trial}: tạo / cập nhật lead của chat rồi đặt chỗ học thử vào một buổi, trong cùng một transaction. Có
     * SĐT hoặc email là đủ; tên trẻ không nhận (chỉ tuổi), cùng nguyên tắc với {@link AiLeadRequest}.
     */
    public record AiTrialBookingRequest(
            @NotNull Integer partnerId,
            @NotBlank String chatId,
            Integer leadId,
            @NotNull Integer scheduleId,
            @Size(max = 255) String parentName,
            @Size(max = 50) String parentPhone,
            @Email @Size(max = 255) String parentEmail,
            @Min(0) @Max(30) Integer childAge,
            @Size(max = 255) String interests,
            @Size(max = 2_000) String summary
    ) {
        @AssertTrue(message = "parentPhone or parentEmail is required")
        public boolean isContactPresent() {
            return (parentPhone != null && !parentPhone.isBlank())
                    || (parentEmail != null && !parentEmail.isBlank());
        }
    }

    public record AiTrialBookingResponse(
            Integer leadId,
            /** true = lead đã có (cùng chat hoặc cùng SĐT / email trong 7 ngày) và được cập nhật. */
            boolean leadUpdated,
            Integer bookingId,
            String className,
            java.time.LocalDate date,
            java.time.LocalTime startTime,
            java.time.LocalTime endTime
    ) {}

    /** Tool {@code schedule_placement_test}: lưu lead và lịch kiểm tra trong cùng transaction. */
    public record AiPlacementBookingRequest(
            @NotNull Integer partnerId,
            @NotBlank String chatId,
            Integer leadId,
            @NotNull LocalDateTime scheduledAt,
            Integer courseId,
            @Size(max = 255) String parentName,
            @Size(max = 50) String parentPhone,
            @Email @Size(max = 255) String parentEmail,
            @Min(0) @Max(30) Integer childAge,
            @Size(max = 255) String interests,
            @Size(max = 2_000) String summary
    ) {
        @AssertTrue(message = "parentPhone or parentEmail is required")
        public boolean isContactPresent() {
            return (parentPhone != null && !parentPhone.isBlank())
                    || (parentEmail != null && !parentEmail.isBlank());
        }
    }

    public record AiPlacementBookingResponse(
            Integer leadId,
            boolean leadUpdated,
            Integer placementTestId,
            LocalDateTime scheduledAt,
            Integer courseId,
            String courseTitle
    ) {}

    /** Tool {@code request_handoff}: khách đòi gặp người / AI bí 2 lần / khiếu nại. */
    public record AiHandoffRequest(
            @NotNull Integer partnerId,
            @NotBlank String chatId,
            @NotBlank @Size(max = 500) String reason
    ) {}
}
