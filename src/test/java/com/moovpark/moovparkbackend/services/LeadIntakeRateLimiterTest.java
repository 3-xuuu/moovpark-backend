package com.moovpark.moovparkbackend.services;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LeadIntakeRateLimiterTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final LeadIntakeRateLimiter limiter = new LeadIntakeRateLimiter(new InMemoryRateLimitStore(), meters);

    @Test
    void sixthSubmissionFromSameIpAndTenantIsRejected() {
        for (int i = 0; i < 5; i++) assertTrue(limiter.tryAcquireForm("203.0.113.1", "moov"));

        assertFalse(limiter.tryAcquireForm("203.0.113.1", "moov"));
        assertEquals(1.0, meters.counter("public_intake_rate_limited_total", "endpoint", "tenant_form").count());
    }

    @Test
    void otherIpIsNotAffectedByOneNoisyIp() {
        for (int i = 0; i < 6; i++) limiter.tryAcquireForm("203.0.113.1", "moov");

        assertTrue(limiter.tryAcquireForm("203.0.113.2", "moov"));
    }

    @Test
    void oneIpRotatingAcrossFormsHitsTheIpWideLimit() {
        // 4 endpoints x 3 hits stays under each endpoint's own limit of 5, but is 12 hits from one IP.
        int accepted = 0;
        for (int round = 0; round < 3; round++) {
            for (String endpoint : new String[]{"talent_employer", "franchise_inquiry", "event_register", "testimonial_submit"}) {
                if (limiter.tryAcquirePublicIntake("203.0.113.1", endpoint)) accepted++;
            }
        }

        assertEquals(10, accepted);
    }

    @Test
    void manyIpsCannotExceedTheTenantHourlyLimit() {
        int accepted = 0;
        for (int i = 0; i < 150; i++) {
            if (limiter.tryAcquireTenantTotal("moov")) accepted++;
        }

        assertEquals(100, accepted);
        assertTrue(meters.counter("public_intake_rate_limited_total", "endpoint", "tenant_total").count() > 0);
    }

    @Test
    void keyedBucketDoesNotConsumeTheIpWideLimit() {
        for (int i = 0; i < 5; i++) assertTrue(limiter.tryAcquireKeyed("203.0.113.1", "certificate-verify"));
        assertFalse(limiter.tryAcquireKeyed("203.0.113.1", "certificate-verify"));

        // The same visitor can still use the contact form.
        assertTrue(limiter.tryAcquireContactForm("203.0.113.1"));
    }

    @Test
    void webhookBucketIsIndependentOfFormBuckets() {
        for (int i = 0; i < 6; i++) limiter.tryAcquireForm("203.0.113.1", "moov");

        assertTrue(limiter.tryAcquireWebhook("moov"));
    }

    @Test
    void affiliateClicksAreCappedPerIp() {
        int accepted = 0;
        for (int i = 0; i < 100; i++) {
            if (limiter.tryAcquireAffiliateClick("203.0.113.1")) accepted++;
        }
        assertEquals(60, accepted);
        assertTrue(limiter.tryAcquireAffiliateClick("203.0.113.2"));
    }
}
