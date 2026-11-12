package com.moovpark.moovparkbackend.services.security;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PublicIntakeDeduplicationServiceTest {

    @Test
    void fingerprintIsDeterministicAndLengthDelimited() {
        String first = PublicIntakeDeduplicationService.fingerprint("contact", "ab", "c");
        String repeated = PublicIntakeDeduplicationService.fingerprint("contact", "ab", "c");
        String ambiguousWithoutLengths = PublicIntakeDeduplicationService.fingerprint("contact", "a", "bc");

        assertEquals(64, first.length());
        assertEquals(first, repeated);
        assertNotEquals(first, ambiguousWithoutLengths);
    }

    @Test
    void duplicateOutcomeUsesOnlyBoundedMetricLabels() {
        var jdbc = org.mockito.Mockito.mock(org.springframework.jdbc.core.JdbcTemplate.class);
        org.mockito.Mockito.when(jdbc.update(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.<Object[]>any())).thenReturn(0);
        var meters = new SimpleMeterRegistry();
        var service = new PublicIntakeDeduplicationService(jdbc, meters);

        var claim = service.claim("contact", java.time.Duration.ofHours(24), "private@example.com", "secret message");

        assertEquals(false, claim.accepted());
        assertEquals(1.0, meters.counter("public_intake_total", "endpoint", "contact", "outcome", "duplicate").count());
        assertEquals(1.0, meters.counter("public_intake_duplicate_total", "endpoint", "contact").count());
    }
}
