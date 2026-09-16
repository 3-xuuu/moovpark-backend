package com.moovpark.moovparkbackend.dto.response;

/** Minimal AI entitlement exposed to the authenticated family app. */
public record AiParentEntitlementResponse(
        boolean enabled,
        boolean available,
        Integer remaining,
        boolean unlimited,
        boolean stale
) {}
