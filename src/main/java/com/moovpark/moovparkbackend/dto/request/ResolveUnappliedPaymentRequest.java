package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Kế toán đóng một khoản tiền chưa áp được.
 *
 * @param resolution {@code HANDLED_MANUALLY} (đã xử lý tay: áp vào đơn khác, nhận làm tiền cọc...) hoặc
 *                   {@code REFUNDED_OUTSIDE} (đã hoàn lại cho phụ huynh ngoài hệ thống).
 * @param note       bắt buộc — dấu vết kiểm toán: hoàn qua đâu, mã chứng từ, áp vào đơn nào.
 */
public record ResolveUnappliedPaymentRequest(
        @NotBlank String resolution,
        @NotBlank @Size(max = 1000) String note) {}
