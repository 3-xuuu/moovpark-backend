package com.moovpark.moovparkbackend.services.security;

import com.moovpark.moovparkbackend.config.BotProtectionProperties;
import com.moovpark.moovparkbackend.exceptions.BotVerificationFailedException;
import com.moovpark.moovparkbackend.exceptions.BotVerificationUnavailableException;
import com.moovpark.moovparkbackend.integration.turnstile.TurnstileClient;
import com.moovpark.moovparkbackend.integration.turnstile.TurnstileProviderException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Locale;

/** Central policy for browser-originated public form verification. */
@Slf4j
@Service
public class BotVerificationService {

    private final BotProtectionProperties properties;
    private final TurnstileClient client;
    private final MeterRegistry meters;

    public BotVerificationService(BotProtectionProperties properties, TurnstileClient client, MeterRegistry meters) {
        this.properties = properties;
        this.client = client;
        this.meters = meters;
    }

    public void verify(String token, String expectedAction, String expectedHostname, String clientIp) {
        BotProtectionProperties.Mode mode = properties.modeFor(expectedAction);
        if (mode == BotProtectionProperties.Mode.OFF) {
            record(expectedAction, "off");
            return;
        }

        if (token == null || token.isBlank()) {
            rejectOrObserve(mode, expectedAction, "missing");
            return;
        }

        TurnstileClient.VerificationResult result;
        Timer.Sample latency = Timer.start(meters);
        try {
            result = client.verify(token, clientIp);
            latency.stop(latencyTimer(expectedAction));
        } catch (TurnstileProviderException providerError) {
            latency.stop(latencyTimer(expectedAction));
            record(expectedAction, "provider_error");
            log.warn("Turnstile provider error: action={}", expectedAction);
            if (mode == BotProtectionProperties.Mode.ENFORCE) {
                throw new BotVerificationUnavailableException();
            }
            return;
        }

        if (isServerSideFault(result)) {
            // Our own secret or request is wrong, not the visitor's token. Treating it as "verification failed"
            // would tell every real user to retry forever while nothing is ever logged.
            record(expectedAction, "provider_error");
            log.error("Turnstile rejected our request (check TURNSTILE_SECRET_KEY): action={} codes={}",
                    expectedAction, result.errorCodes());
            if (mode == BotProtectionProperties.Mode.ENFORCE) {
                throw new BotVerificationUnavailableException();
            }
            return;
        }

        String outcome = outcome(result, expectedAction, expectedHostname);
        if ("accepted".equals(outcome)) {
            record(expectedAction, outcome);
            return;
        }
        rejectOrObserve(mode, expectedAction, outcome);
    }

    private static boolean isServerSideFault(TurnstileClient.VerificationResult result) {
        if (result.success()) return false;
        var codes = result.errorCodes();
        return codes.contains("invalid-input-secret") || codes.contains("missing-input-secret")
                || codes.contains("internal-error") || codes.contains("bad-request");
    }

    private void rejectOrObserve(BotProtectionProperties.Mode mode, String action, String outcome) {
        record(action, outcome);
        log.info("Turnstile verification rejected: action={} reason={}", action, outcome);
        if (mode == BotProtectionProperties.Mode.ENFORCE) {
            throw new BotVerificationFailedException();
        }
    }

    private static String outcome(TurnstileClient.VerificationResult result, String action, String hostname) {
        if (!result.success()) {
            return result.errorCodes().contains("timeout-or-duplicate") ? "expired_or_duplicate" : "rejected";
        }
        if (!same(result.action(), action)) return "wrong_action";
        if (!same(result.hostname(), hostname)) return "wrong_hostname";
        return "accepted";
    }

    private static boolean same(String actual, String expected) {
        if (actual == null || expected == null) return false;
        return actual.trim().toLowerCase(Locale.ROOT).equals(expected.trim().toLowerCase(Locale.ROOT));
    }

    private Timer latencyTimer(String action) {
        return Timer.builder("bot_verification_latency").tag("action", safeAction(action)).register(meters);
    }

    private void record(String action, String result) {
        meters.counter("bot_verification_total", "action", safeAction(action), "result", result).increment();
    }

    private static String safeAction(String action) {
        if (action == null || !action.matches("[a-z0-9_]{1,40}")) return "invalid";
        return action;
    }
}
