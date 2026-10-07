package com.moovpark.moovparkbackend.services.payment;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentCallbackRateLimiterTest {

    /** Clock chỉnh tay được để test hết cửa sổ mà không phải chờ 10 phút. */
    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-10-07T10:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void blocksAfterQuotaAndResetsAfterWindow() {
        MutableClock clock = new MutableClock();
        PaymentCallbackRateLimiter limiter = new PaymentCallbackRateLimiter(3, clock);

        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isTrue();
        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isTrue();
        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isTrue();
        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isFalse();

        clock.now = clock.now.plus(Duration.ofMinutes(11));
        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isTrue();
    }

    @Test
    void quotaIsPerIpAndPerProvider() {
        PaymentCallbackRateLimiter limiter = new PaymentCallbackRateLimiter(1, new MutableClock());

        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isTrue();
        assertThat(limiter.tryAcquire("PAYPAL", "1.1.1.1")).isFalse();
        assertThat(limiter.tryAcquire("PAYPAL", "2.2.2.2")).isTrue();
        assertThat(limiter.tryAcquire("STRIPE", "1.1.1.1")).isTrue();
    }
}
