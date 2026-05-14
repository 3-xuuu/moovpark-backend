package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import jakarta.validation.constraints.NotBlank;

/**
 * Request DTOs cho Subscription module.
 */
public class SubscriptionRequests {

    /**
     * Request tạo checkout session cho upgrade gói.
     *
     * WHY billingPeriod nullable thay vì @NotNull?
     * -> Backward compatibility: client cũ chưa gửi field này → default MONTHLY.
     *
     * WHY centerCount nullable?
     * -> Chỉ PROFESSIONAL_PLUS cần (slider số trung tâm). Plan khác → ignore.
     *    Null → fallback về minCenters của plan tương ứng.
     */
    public record UpgradeRequest(
            @NotBlank(message = "Plan name is required")
            String planName,
            BillingPeriod billingPeriod,
            Integer centerCount
    ) {
        public BillingPeriod effectiveBillingPeriod() {
            return billingPeriod != null ? billingPeriod : BillingPeriod.MONTHLY;
        }
    }
}
