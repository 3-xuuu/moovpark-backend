package com.moovpark.moovparkbackend.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Counters shared by every backend instance through PostgreSQL. One atomic upsert per hit, so
 * concurrent requests on different instances cannot undercount.
 *
 * <p>If the database is unreachable the store degrades to per-instance counting instead of failing the
 * form: a rate limiter must not become the outage.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.rate-limit.store", havingValue = "database")
public class JdbcRateLimitStore implements RateLimitStore {

    private static final String UPSERT_SQL = """
            INSERT INTO public_intake_rate_counters (bucket, window_started_at, hits)
            VALUES (?, CURRENT_TIMESTAMP, 1)
            ON CONFLICT (bucket) DO UPDATE SET
                hits = CASE
                    WHEN public_intake_rate_counters.window_started_at <= CURRENT_TIMESTAMP - make_interval(secs => ?)
                    THEN 1 ELSE public_intake_rate_counters.hits + 1 END,
                window_started_at = CASE
                    WHEN public_intake_rate_counters.window_started_at <= CURRENT_TIMESTAMP - make_interval(secs => ?)
                    THEN CURRENT_TIMESTAMP ELSE public_intake_rate_counters.window_started_at END
            RETURNING hits
            """;

    /** Windows never exceed an hour, so anything older than a day is dead. */
    private static final String PURGE_SQL =
            "DELETE FROM public_intake_rate_counters WHERE window_started_at < CURRENT_TIMESTAMP - INTERVAL '1 day'";
    private static final int PURGE_ONE_IN = 200;

    private final JdbcTemplate jdbc;
    private final InMemoryRateLimitStore fallback = new InMemoryRateLimitStore();

    public JdbcRateLimitStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public int increment(String key, Duration window) {
        try {
            double seconds = window.toMillis() / 1000.0;
            Integer hits = jdbc.queryForObject(UPSERT_SQL, Integer.class, hash(key), seconds, seconds);
            if (ThreadLocalRandom.current().nextInt(PURGE_ONE_IN) == 0) jdbc.update(PURGE_SQL);
            return hits == null ? 1 : hits;
        } catch (RuntimeException databaseFailure) {
            log.warn("Shared rate-limit store unavailable, counting per instance: {}",
                    databaseFailure.getClass().getSimpleName());
            return fallback.increment(key, window);
        }
    }

    @Override
    public int peek(String key, Duration window) {
        try {
            double seconds = window.toMillis() / 1000.0;
            Integer hits = jdbc.queryForObject(
                    "SELECT hits FROM public_intake_rate_counters WHERE bucket = ? AND window_started_at > CURRENT_TIMESTAMP - make_interval(secs => ?)",
                    Integer.class, hash(key), seconds);
            return hits == null ? 0 : hits;
        } catch (RuntimeException databaseFailure) {
            return fallback.peek(key, window);
        }
    }

    @Override
    public void reset(String key) {
        try {
            jdbc.update("DELETE FROM public_intake_rate_counters WHERE bucket = ?", hash(key));
        } catch (RuntimeException databaseFailure) {
            fallback.reset(key);
        }
    }

    static String hash(String key) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable.", impossible);
        }
    }
}
