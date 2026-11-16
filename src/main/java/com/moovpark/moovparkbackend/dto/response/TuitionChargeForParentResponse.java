package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 1 khoản học phí cho màn "Học phí" trên app family — dùng CHUNG cho list
 * ({@code GET /api/app/tuition-charges/for-parent}, chỉ DUE) và status-check
 * sau khi PH bấm trả ({@code GET /api/app/tuition-charges/{id}/status}, mọi
 * trạng thái — {@link #status} là field caller cần đọc để biết webhook đã
 * xác nhận chưa).
 */
public record TuitionChargeForParentResponse(
        Integer id,
        Integer studentId,
        String studentName,
        String className,
        String planName,
        BigDecimal totalAmount,
        String currencyCode,
        LocalDate dueDate,
        TuitionChargeStatus status,
        /** TC-C-09: trạng thái link thanh toán gần nhất (PENDING/PAID/FAILED/CANCELLED); null nếu chưa từng tạo link. */
        String lastPaymentStatus
) {}
