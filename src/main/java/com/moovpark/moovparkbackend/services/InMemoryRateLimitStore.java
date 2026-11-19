package com.moovpark.moovparkbackend.services;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-instance counters. Correct for a single backend instance; with N instances the effective limit
 * becomes limit x N, which is why {@link JdbcRateLimitStore} exists.
 */
@Component
@ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "memory", matchIfMissing = true)
public class InMemoryRateLimitStore implements RateLimitStore {

    /** Sweep expired entries once the table grows past this size. */
    private static final int SWEEP_THRESHOLD = 1_000;

    private record Counter(Instant windowStart, Duration window, AtomicInteger hits) {
        boolean expired(Instant now) {
            return windowStart.plus(window).isBefore(now);
        }
    }

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    @Override
    public int increment(String key, Duration window) {
        Instant now = Instant.now();
        if (counters.size() > SWEEP_THRESHOLD) {
            counters.entrySet().removeIf(entry -> entry.getValue().expired(now));
        }
        Counter counter = counters.compute(key, (k, existing) ->
                existing == null || existing.expired(now)
                        ? new Counter(now, window, new AtomicInteger(0))
                        : existing);
        return counter.hits().incrementAndGet();
    }

    @Override
    public int peek(String key, Duration window) {
        Counter counter = counters.get(key);
        if (counter == null || counter.expired(Instant.now())) return 0;
        return counter.hits().get();
    }

    @Override
    public void reset(String key) {
        counters.remove(key);
    }
}
