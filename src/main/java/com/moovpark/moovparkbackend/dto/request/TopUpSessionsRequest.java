package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Request nạp thêm buổi vào 1 MoovPass Session Pass hiện có.
 * {@code amount} optional — có thì ghi nhận doanh thu, không thì chỉ cộng buổi.
 */
public record TopUpSessionsRequest(
        @NotNull @Positive Integer additionalSessions,
        BigDecimal amount,
        String note,
        /** Index tài khoản ngân hàng nhận tiền (trong list của ROOT tenant). */
        Integer bankAccountIndex
) {}
