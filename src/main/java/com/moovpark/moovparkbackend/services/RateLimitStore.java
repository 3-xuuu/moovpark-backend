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

    /** Current hits in the active window without counting a new hit. */
    int peek(String key, Duration window);

    /** Clear a counter (e.g. a successful login resets the failed-attempt counter). */
    void reset(String key);
}
