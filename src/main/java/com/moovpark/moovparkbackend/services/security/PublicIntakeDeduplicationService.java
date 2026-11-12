package com.moovpark.moovparkbackend.services.security;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/** Atomic cooldown for browser-originated public form side effects. */
@Service
@RequiredArgsConstructor
public class PublicIntakeDeduplicationService {

    private static final String CLAIM_SQL = """
            INSERT INTO public_intake_fingerprints (fingerprint, endpoint, expires_at)
            VALUES (?, ?, ?)
            ON CONFLICT (fingerprint) DO UPDATE SET
                endpoint = EXCLUDED.endpoint,
                expires_at = EXCLUDED.expires_at
            WHERE public_intake_fingerprints.expires_at <= CURRENT_TIMESTAMP
            """;

    private final JdbcTemplate jdbc;
    private final MeterRegistry meters;

    public Claim claim(String endpoint, Duration cooldown, String... canonicalFields) {
        if (endpoint == null || !endpoint.matches("[a-z0-9_]{1,40}")) {
            throw new IllegalArgumentException("Invalid public intake endpoint.");
        }
        if (cooldown == null || cooldown.isZero() || cooldown.isNegative()) {
            throw new IllegalArgumentException("Public intake cooldown must be positive.");
        }

        jdbc.update("DELETE FROM public_intake_fingerprints WHERE expires_at <= CURRENT_TIMESTAMP");
        String fingerprint = fingerprint(endpoint, canonicalFields);
        int changed = jdbc.update(CLAIM_SQL, fingerprint, endpoint,
                Timestamp.from(Instant.now().plus(cooldown)));
        boolean accepted = changed == 1;
        String outcome = accepted ? "accepted" : "duplicate";
        meters.counter("public_intake_total", "endpoint", endpoint, "outcome", outcome).increment();
        if (!accepted) {
            meters.counter("public_intake_duplicate_total", "endpoint", endpoint).increment();
        }
        return new Claim(fingerprint, accepted);
    }

    public void release(Claim claim) {
        if (claim != null && claim.accepted()) {
            jdbc.update("DELETE FROM public_intake_fingerprints WHERE fingerprint = ?", claim.fingerprint());
        }
    }

    static String fingerprint(String endpoint, String... fields) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            add(digest, endpoint);
            if (fields != null) {
                for (String field : fields) add(digest, field);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable.", impossible);
        }
    }

    private static void add(MessageDigest digest, String value) {
        if (value == null) {
            digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(-1).array());
            return;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }

    public record Claim(String fingerprint, boolean accepted) {}
}
