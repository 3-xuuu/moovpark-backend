package com.moovpark.moovparkbackend.services;

import java.time.Duration;

/** Counter storage behind {@link LeadIntakeRateLimiter}. One implementation per deployment shape. */
public interface RateLimitStore {

    /**
     * Counts one hit for {@code key} in a fixed window that starts at the first hit.
     *
     * @return hits in the current window, including this one
     */
    int increment(String key, Duration window);
}
