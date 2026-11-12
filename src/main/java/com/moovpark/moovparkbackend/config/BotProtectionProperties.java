package com.moovpark.moovparkbackend.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Cấu hình chống bot cho các form public. Đọc env trực tiếp để có thể bật/tắt
 * theo môi trường mà không cần sửa application.yml.
 */
@Component
public class BotProtectionProperties {

    public enum Mode { OFF, OBSERVE, ENFORCE }

    private final Mode mode;
    private final Map<String, Mode> actionModes;
    private final String secretKey;
    private final String verifyUrl;
    private final long connectTimeoutMs;
    private final long readTimeoutMs;

    @Autowired
    public BotProtectionProperties(
            @Value("${app.bot-protection.mode:${BOT_PROTECTION_MODE:OFF}}") String mode,
            @Value("${app.bot-protection.secret-key:${TURNSTILE_SECRET_KEY:}}") String secretKey,
            @Value("${app.bot-protection.verify-url:${TURNSTILE_VERIFY_URL:https://challenges.cloudflare.com/turnstile/v0/siteverify}}") String verifyUrl,
            @Value("${app.bot-protection.connect-timeout-ms:${TURNSTILE_CONNECT_TIMEOUT_MS:1000}}") long connectTimeoutMs,
            @Value("${app.bot-protection.read-timeout-ms:${TURNSTILE_READ_TIMEOUT_MS:2000}}") long readTimeoutMs,
            @Value("${app.bot-protection.action-modes:${BOT_PROTECTION_ACTION_MODES:}}") String actionModes) {
        try {
            this.mode = Mode.valueOf(mode.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException invalidMode) {
            throw new IllegalStateException("Invalid bot-protection mode. Expected OFF, OBSERVE, or ENFORCE.");
        }
        this.actionModes = parseActionModes(actionModes);
        this.secretKey = secretKey == null ? "" : secretKey.trim();
        this.verifyUrl = verifyUrl == null ? "" : verifyUrl.trim();
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;

        boolean anyActive = this.mode != Mode.OFF || this.actionModes.values().stream().anyMatch(m -> m != Mode.OFF);
        if (anyActive && this.secretKey.isBlank()) {
            throw new IllegalStateException("Bot protection requires TURNSTILE_SECRET_KEY in OBSERVE or ENFORCE mode.");
        }
        if (this.verifyUrl.isBlank()) {
            throw new IllegalStateException("Turnstile verify URL must not be blank.");
        }
        if (connectTimeoutMs <= 0 || readTimeoutMs <= 0) {
            throw new IllegalStateException("Turnstile timeouts must be positive.");
        }
    }

    /** Backwards-compatible constructor: no per-action overrides. */
    public BotProtectionProperties(String mode, String secretKey, String verifyUrl,
                                   long connectTimeoutMs, long readTimeoutMs) {
        this(mode, secretKey, verifyUrl, connectTimeoutMs, readTimeoutMs, "");
    }

    /** Global default mode. Per-action overrides come from {@link #modeFor(String)}. */
    public Mode mode() { return mode; }

    /**
     * Effective mode for one action. {@code BOT_PROTECTION_ACTION_MODES=main_contact=ENFORCE,tenant_lead=OBSERVE}
     * lets the rollout move one action at a time, and lets rollback target a single action.
     */
    public Mode modeFor(String action) {
        return actionModes.getOrDefault(action == null ? "" : action, mode);
    }

    private static Map<String, Mode> parseActionModes(String raw) {
        Map<String, Mode> parsed = new HashMap<>();
        if (raw == null || raw.isBlank()) return parsed;
        for (String entry : raw.split(",")) {
            if (entry.isBlank()) continue;
            String[] parts = entry.split("=", 2);
            if (parts.length != 2 || !parts[0].trim().matches("[a-z0-9_]{1,40}")) {
                throw new IllegalStateException("Invalid bot-protection action mode entry. Expected action=MODE.");
            }
            try {
                parsed.put(parts[0].trim(), Mode.valueOf(parts[1].trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException invalidMode) {
                throw new IllegalStateException("Invalid bot-protection action mode. Expected OFF, OBSERVE, or ENFORCE.");
            }
        }
        return parsed;
    }
    public String secretKey() { return secretKey; }
    public String verifyUrl() { return verifyUrl; }
    public long connectTimeoutMs() { return connectTimeoutMs; }
    public long readTimeoutMs() { return readTimeoutMs; }
}
