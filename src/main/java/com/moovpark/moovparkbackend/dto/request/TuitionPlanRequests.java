package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;

import java.math.BigDecimal;

/**
 * DTOs cho TuitionPlan requests — center tự quản bảng giá học phí của mình
 * (khác {@code KeyConfigRequests}: giá MoovPass Entry/Day/Session là catalog
 * toàn nền tảng do SYSTEM_ADMIN cấu hình).
 */
public class TuitionPlanRequests {

    /**
     * WHY 1 DTO cho cả Create/Update: {@code id} null = create, có giá trị =
     * update (close old + create new, mirror SaveKeyConfigRequest).
     */
    public record SaveTuitionPlanRequest(
            Integer id,
            String name,
            TuitionChargeType chargeType,
            Integer sessions,
            BigDecimal price,
            BigDecimal pricePerSession,
            String currencyCode,
            Integer dueDays
    ) {}

    /** Gắn 1 plan vào 1 lớp. {@code priceOverride} null = ăn nguyên giá plan. */
    public record AttachPlanToClassRequest(
            BigDecimal priceOverride
    ) {}
}
