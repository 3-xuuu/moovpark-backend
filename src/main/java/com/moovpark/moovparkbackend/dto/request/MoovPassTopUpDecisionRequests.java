package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * Staff duyệt/từ chối yêu cầu nạp buổi (docs/TUITION_PLAN.md Pha 3).
 */
public class MoovPassTopUpDecisionRequests {

    /**
     * WHY staff nhập {@code approvedSessions} thay vì dùng luôn
     * {@code requestedSessions} của phụ huynh? — Đây chính là chỗ "tư vấn":
     * staff có thể chốt số buổi khác đi sau khi trao đổi với phụ huynh (ít
     * hơn nếu phụ huynh chỉ cần vài buổi lấp lịch, nhiều hơn nếu muốn gợi ý
     * mua gói lớn hơn).
     *
     * <p>WHY {@code discountAmount} — số tiền giảm, KHÔNG cho staff gõ tự do
     * {@code totalAmount}? Giá gốc PHẢI tự tính từ đơn giá × số buổi để không
     * ai gõ nhầm hoặc gõ tuỳ ý một số tiền không liên quan tới bảng giá. Giảm
     * giá là ngoại lệ CÓ GHI LÝ DO, mirror đúng shape
     * {@code TuitionCharge.discountAmount/discountReason}.</p>
     */
    public record ApproveRequest(
            @NotNull(message = "approvedSessions is required")
            @Min(value = 1, message = "Number of sessions must be greater than 0")
            @Max(value = 100, message = "Maximum 100 sessions per top-up")
            Integer approvedSessions,

            @PositiveOrZero(message = "Discount amount cannot be negative")
            BigDecimal discountAmount,

            String discountReason
    ) {}

    public record RejectRequest(
            @NotBlank(message = "reason is required") String reason
    ) {}
}
