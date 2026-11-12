package com.moovpark.moovparkbackend.services.security;

import com.moovpark.moovparkbackend.config.BotProtectionProperties;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.integration.turnstile.TurnstileClient;
import com.moovpark.moovparkbackend.integration.turnstile.TurnstileProviderException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BotVerificationServiceTest {

    private static final String ACTION = "main_contact";
    private static final String HOST = "moovpark.com";

    @Test
    void offSkipsProvider() {
        AtomicInteger calls = new AtomicInteger();
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("OFF", (token, ip) -> {
            calls.incrementAndGet();
            throw new AssertionError("provider must not be called");
        }, meters);

        service.verify(null, ACTION, HOST, "203.0.113.7");

        assertEquals(0, calls.get());
        assertEquals(1.0, count(meters, "off"));
    }

    @Test
    void enforceAcceptsMatchingSuccess() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(true, ACTION, HOST, List.of()), meters);

        assertDoesNotThrow(() -> service.verify("valid-token", ACTION, HOST, "203.0.113.7"));
        assertEquals(1.0, count(meters, "accepted"));
    }

    @Test
    void enforceRejectsMissingToken() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE", result(true, ACTION, HOST, List.of()), meters);

        BotVerificationFailedException error = assertThrows(BotVerificationFailedException.class,
                () -> service.verify(" ", ACTION, HOST, null));

        assertEquals("BOT_VERIFICATION_FAILED", error.getErrorCode());
        assertEquals(1.0, count(meters, "missing"));
    }

    @Test
    void enforceRejectsProviderRejection() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(false, null, null, List.of("invalid-input-response")), meters);

        assertThrows(BotVerificationFailedException.class,
                () -> service.verify("bad-token", ACTION, HOST, null));
        assertEquals(1.0, count(meters, "rejected"));
    }

    @Test
    void enforceClassifiesExpiredOrReusedToken() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(false, null, null, List.of("timeout-or-duplicate")), meters);

        assertThrows(BotVerificationFailedException.class,
                () -> service.verify("old-token", ACTION, HOST, null));
        assertEquals(1.0, count(meters, "expired_or_duplicate"));
    }

    @Test
    void enforceRejectsWrongAction() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(true, "talent_employer", HOST, List.of()), meters);

        assertThrows(BotVerificationFailedException.class,
                () -> service.verify("token", ACTION, HOST, null));
        assertEquals(1.0, count(meters, "wrong_action"));
    }

    @Test
    void enforceRejectsWrongHostname() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(true, ACTION, "evil.example", List.of()), meters);

        assertThrows(BotVerificationFailedException.class,
                () -> service.verify("token", ACTION, HOST, null));
        assertEquals(1.0, count(meters, "wrong_hostname"));
    }

    @Test
    void hostnameAndActionComparisonIsCaseInsensitive() {
        BotVerificationService service = service("ENFORCE",
                result(true, "MAIN_CONTACT", "MOOVPARK.COM", List.of()), new SimpleMeterRegistry());

        assertDoesNotThrow(() -> service.verify("token", ACTION, HOST, null));
    }

    @Test
    void enforceMapsProviderFailureToUnavailable() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE", (token, ip) -> {
            throw new TurnstileProviderException("generic provider failure");
        }, meters);

        BotVerificationUnavailableException error = assertThrows(BotVerificationUnavailableException.class,
                () -> service.verify("token", ACTION, HOST, null));

        assertEquals("BOT_VERIFICATION_UNAVAILABLE", error.ERROR_CODE);
        assertEquals(1.0, count(meters, "provider_error"));
    }

    @Test
    void observeNeverRejectsVerificationOrProviderFailure() {
        BotVerificationService rejected = service("OBSERVE",
                result(false, null, null, List.of("invalid-input-response")), new SimpleMeterRegistry());
        BotVerificationService unavailable = service("OBSERVE", (token, ip) -> {
            throw new TurnstileProviderException("provider unavailable");
        }, new SimpleMeterRegistry());

        assertDoesNotThrow(() -> rejected.verify("bad-token", ACTION, HOST, null));
        assertDoesNotThrow(() -> unavailable.verify("token", ACTION, HOST, null));
        assertDoesNotThrow(() -> rejected.verify(null, ACTION, HOST, null));
    }

    @Test
    void wrongSecretIsAnOutageNotAVisitorFailure() {
        var meters = new SimpleMeterRegistry();
        BotVerificationService service = service("ENFORCE",
                result(false, null, null, List.of("invalid-input-secret")), meters);

        assertThrows(BotVerificationUnavailableException.class,
                () -> service.verify("token", ACTION, HOST, null));
        assertEquals(1.0, count(meters, "provider_error"));
    }

    @Test
    void wrongSecretDoesNotRejectInObserve() {
        BotVerificationService service = service("OBSERVE",
                result(false, null, null, List.of("invalid-input-secret")), new SimpleMeterRegistry());

        assertDoesNotThrow(() -> service.verify("token", ACTION, HOST, null));
    }

    @Test
    void perActionModeOverridesTheGlobalMode() {
        var properties = new BotProtectionProperties("OBSERVE", "test-secret", "https://example.test/siteverify",
                1000, 2000, "main_contact=ENFORCE");
        var service = new BotVerificationService(properties,
                result(false, null, null, List.of("invalid-input-response")), new SimpleMeterRegistry());

        assertThrows(BotVerificationFailedException.class, () -> service.verify("bad", "main_contact", HOST, null));
        assertDoesNotThrow(() -> service.verify("bad", "tenant_lead", HOST, null));
    }

    private static BotVerificationService service(String mode, TurnstileClient client, SimpleMeterRegistry meters) {
        var properties = new BotProtectionProperties(mode, "test-secret", "https://example.test/siteverify", 1000, 2000);
        return new BotVerificationService(properties, client, meters);
    }

    private static TurnstileClient result(boolean success, String action, String hostname, List<String> codes) {
        return (token, ip) -> new TurnstileClient.VerificationResult(success, action, hostname, codes);
    }

    private static double count(SimpleMeterRegistry meters, String result) {
        return meters.get("bot_verification_total").tag("action", ACTION).tag("result", result).counter().count();
    }
}
