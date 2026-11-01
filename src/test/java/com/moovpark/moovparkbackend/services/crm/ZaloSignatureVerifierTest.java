package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.integration.zalo.ZaloSignatureVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chữ ký webhook Zalo: công thức sha256(appId + body + timestamp + oaSecret), tiền tố mac=, chống phát lại, thiếu secret. */
class ZaloSignatureVerifierTest {

    private static final Duration TOL = Duration.ofMinutes(5);
    private static final Instant NOW = Instant.parse("2026-11-02T01:00:00Z");
    private static final String TS = String.valueOf(NOW.toEpochMilli());
    private static final String BODY = "{\"app_id\":\"app1\",\"timestamp\":\"" + TS + "\"}";

    private static String sign(String appId, String body, String ts, String secret) {
        return "mac=" + ZaloSignatureVerifier.sha256Hex(appId + body + ts + secret);
    }

    @Test
    @DisplayName("Chữ ký đúng (có và không có tiền tố mac=, hoa thường đều được) thì qua")
    void validSignature() {
        String sig = sign("app1", BODY, TS, "secret");
        assertTrue(ZaloSignatureVerifier.verify("app1", "secret", BODY, TS, sig, TOL, NOW));
        assertTrue(ZaloSignatureVerifier.verify("app1", "secret", BODY, TS, sig.substring(4), TOL, NOW));
        assertTrue(ZaloSignatureVerifier.verify("app1", "secret", BODY, TS, sig.toUpperCase(), TOL, NOW));
    }

    @Test
    @DisplayName("Sai secret, body bị sửa, sai appId đều bị từ chối")
    void tampering() {
        String sig = sign("app1", BODY, TS, "secret");
        assertFalse(ZaloSignatureVerifier.verify("app1", "khac", BODY, TS, sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", BODY + " ", TS, sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app2", "secret", BODY, TS, sig, TOL, NOW));
    }

    @Test
    @DisplayName("Timestamp lệch quá 5 phút (phát lại) bị từ chối, trong hạn thì qua")
    void replayWindow() {
        String old = String.valueOf(NOW.minusSeconds(301).toEpochMilli());
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", BODY, old, sign("app1", BODY, old, "secret"), TOL, NOW));
        String ok = String.valueOf(NOW.minusSeconds(299).toEpochMilli());
        assertTrue(ZaloSignatureVerifier.verify("app1", "secret", BODY, ok, sign("app1", BODY, ok, "secret"), TOL, NOW));
    }

    @Test
    @DisplayName("Thiếu secret, appId, header hoặc timestamp thì luôn từ chối, không bao giờ chấp nhận không ký")
    void missingInputsAlwaysReject() {
        String sig = sign("app1", BODY, TS, "secret");
        assertFalse(ZaloSignatureVerifier.verify("app1", "", BODY, TS, sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("", "secret", BODY, TS, sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", BODY, TS, null, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", BODY, null, sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", BODY, "khong-phai-so", sig, TOL, NOW));
        assertFalse(ZaloSignatureVerifier.verify("app1", "secret", null, TS, sig, TOL, NOW));
    }
}
