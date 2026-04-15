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
     *    Tránh break existing frontend deployments khi backend deploy trước.
     */
    public record UpgradeRequest(
            @NotBlank(message = "Plan name is required")
            String planName,   // "Professional" | "Professional Plus" | "Enterprise"
            BillingPeriod billingPeriod  // null → default MONTHLY
    ) {
        public BillingPeriod effectiveBillingPeriod() {
            return billingPeriod != null ? billingPeriod : BillingPeriod.MONTHLY;
        }
    }
}
