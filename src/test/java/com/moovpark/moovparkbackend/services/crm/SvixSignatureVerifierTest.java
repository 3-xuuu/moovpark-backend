package com.moovpark.moovparkbackend.services.crm;

import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SvixSignatureVerifierTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    private static final String SECRET = "whsec_" + Base64.getEncoder().encodeToString(KEY);
    private static final Duration TOLERANCE = Duration.ofMinutes(5);
    private static final Instant NOW = Instant.parse("2026-10-28T05:00:00Z");
    private static final String ID = "msg_2abc";
    private static final String BODY = "{\"type\":\"email.delivered\",\"data\":{\"email_id\":\"e1\"}}";

    /** Tính chữ ký độc lập với SvixSignatureVerifier.sign, đúng theo đặc tả: HMAC-SHA256(id.timestamp.body), base64. */
    private static String signature(String id, long ts, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
        byte[] raw = mac.doFinal((id + "." + ts + "." + body).getBytes(StandardCharsets.UTF_8));
        return "v1," + Base64.getEncoder().encodeToString(raw);
    }

    private boolean verify(String id, String ts, String sig, String body, String secret) {
        return SvixSignatureVerifier.verify(id, ts, sig, body, secret, TOLERANCE, NOW);
    }

    @Test
    void acceptsValidSignature() throws Exception {
        long ts = NOW.getEpochSecond();
        assertTrue(verify(ID, String.valueOf(ts), signature(ID, ts, BODY), BODY, SECRET));
    }

    @Test
    void acceptsWhenAnyOfSeveralSignaturesMatches() throws Exception {
        long ts = NOW.getEpochSecond();
        String header = "v1,AAAA" + " " + signature(ID, ts, BODY) + " v2,BBBB";
        assertTrue(verify(ID, String.valueOf(ts), header, BODY, SECRET));
    }

    @Test
    void rejectsTamperedBody() throws Exception {
        long ts = NOW.getEpochSecond();
        assertFalse(verify(ID, String.valueOf(ts), signature(ID, ts, BODY), BODY + " ", SECRET));
    }

    @Test
    void rejectsWrongSecret() throws Exception {
        long ts = NOW.getEpochSecond();
        String other = "whsec_" + Base64.getEncoder().encodeToString("another-secret-another-secret-!!".getBytes(StandardCharsets.UTF_8));
        assertFalse(verify(ID, String.valueOf(ts), signature(ID, ts, BODY), BODY, other));
    }

    @Test
    void rejectsReplayOutsideTolerance() throws Exception {
        long old = NOW.minus(Duration.ofMinutes(6)).getEpochSecond();
        assertFalse(verify(ID, String.valueOf(old), signature(ID, old, BODY), BODY, SECRET));
        long future = NOW.plus(Duration.ofMinutes(6)).getEpochSecond();
        assertFalse(verify(ID, String.valueOf(future), signature(ID, future, BODY), BODY, SECRET));
    }

    @Test
    void rejectsMissingPiecesAndBlankSecret() throws Exception {
        long ts = NOW.getEpochSecond();
        String sig = signature(ID, ts, BODY);
        assertFalse(verify(null, String.valueOf(ts), sig, BODY, SECRET));
        assertFalse(verify(ID, null, sig, BODY, SECRET));
        assertFalse(verify(ID, String.valueOf(ts), null, BODY, SECRET));
        assertFalse(verify(ID, String.valueOf(ts), sig, BODY, ""));
        assertFalse(verify(ID, "not-a-number", sig, BODY, SECRET));
    }

    @Test
    void rejectsUnknownSignatureVersion() throws Exception {
        long ts = NOW.getEpochSecond();
        String v2 = signature(ID, ts, BODY).replaceFirst("^v1,", "v2,");
        assertFalse(verify(ID, String.valueOf(ts), v2, BODY, SECRET));
    }
}
