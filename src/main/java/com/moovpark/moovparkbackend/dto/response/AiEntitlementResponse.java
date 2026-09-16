package com.moovpark.moovparkbackend.dto.response;

/** Minimal AI entitlement safe for authenticated consumer applications. */
public record AiEntitlementResponse(
        boolean enabled,
        boolean available,
        Integer remaining,
        boolean unlimited,
        boolean stale
) {}
