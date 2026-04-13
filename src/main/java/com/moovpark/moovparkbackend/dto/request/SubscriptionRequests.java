package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTOs cho Subscription module.
 */
public class SubscriptionRequests {

    /** Request tạo checkout session cho upgrade gói. */
    public record UpgradeRequest(
            @NotBlank(message = "Plan name is required")
            String planName   // "Professional" | "Professional Plus" | "Enterprise"
    ) {}
}
