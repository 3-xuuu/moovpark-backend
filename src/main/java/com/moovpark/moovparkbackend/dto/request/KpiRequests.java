package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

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
            BigDecimal target,
            /** Null = use the root tenant currency. */
            @Pattern(regexp = "[A-Z]{3}", message = "Currency must be ISO 4217")
            String currencyCode
    ) {}

    /**
     * Chủ trường đặt ngưỡng phản hồi (SLA).
     *
     * <p>Chặn trên 7 ngày: một ngưỡng lớn hơn thế không còn là lời hứa phản hồi, và
     * để ngỏ thì cột "vi phạm" sẽ vĩnh viễn bằng 0 — bảng xếp hạng trông đẹp mà vô
     * dụng. Chặn dưới 5 phút vì dưới đó không ai đạt được và cả bảng thành đỏ.</p>
     */
    public record SetSlaRequest(
            @NotNull(message = "Minutes is required")
            @Min(value = 5, message = "SLA must be at least 5 minutes")
            @Max(value = 10080, message = "SLA must be at most 7 days")
            Integer minutes
    ) {}
}
