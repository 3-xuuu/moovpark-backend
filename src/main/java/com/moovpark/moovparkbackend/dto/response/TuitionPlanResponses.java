package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;

import java.math.BigDecimal;

public class TuitionPlanResponses {

    public record TuitionPlanSummary(
            Integer id,
            Integer partnerId,
            String name,
            TuitionChargeType chargeType,
            Integer sessions,
            BigDecimal price,
            BigDecimal pricePerSession,
            String currencyCode,
            Integer dueDays,
            String effectiveFrom,
            String effectiveTo,
            boolean active
    ) {}

    /** 1 dòng trong "danh sách gói đã gắn vào lớp X" — admin xem giá thật sẽ thu. */
    public record ClassTuitionPlanSummary(
            Integer classId,
            Integer tuitionPlanId,
            String planName,
            TuitionChargeType chargeType,
            String currencyCode,
            BigDecimal priceOverride,
            /** Override thắng nếu có, không thì {@code TuitionPlan.resolveAmount(class.numberOfSessions)}. */
            BigDecimal resolvedAmount
    ) {}
}
