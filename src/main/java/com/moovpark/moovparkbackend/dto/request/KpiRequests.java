package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class KpiRequests {

    /** Chủ trường đặt chỉ tiêu tháng cho 1 SALES (staffId null = cả phòng). */
    public record SetTargetRequest(
            Integer staffId,
            @NotBlank(message = "Period (yyyy-MM) is required")
            String period,
            @NotBlank(message = "Metric is required")
            String metric,
            @NotNull(message = "Target is required")
            BigDecimal target
    ) {}
}
