package com.moovpark.moovparkbackend.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BotProtectionPropertiesTest {

    @Test
    void offAllowsMissingSecret() {
        var properties = properties("OFF", "", 1000, 2000);

        assertEquals(BotProtectionProperties.Mode.OFF, properties.mode());
        assertTrue(properties.secretKey().isEmpty());
    }

    @Test
    void observeAndEnforceRequireSecret() {
        for (String mode : new String[]{"OBSERVE", "ENFORCE"}) {
            IllegalStateException error = assertThrows(IllegalStateException.class,
                    () -> properties(mode, "", 1000, 2000));
            assertTrue(error.getMessage().contains("TURNSTILE_SECRET_KEY"));
        }
    }

    @Test
    void rejectsInvalidModeAndTimeouts() {
        assertThrows(IllegalStateException.class, () -> properties("MAYBE", "secret", 1000, 2000));
        assertThrows(IllegalStateException.class, () -> properties("ENFORCE", "secret", 0, 2000));
        assertThrows(IllegalStateException.class, () -> properties("ENFORCE", "secret", 1000, -1));
    }

    @Test
    void actionModeOverridesGlobalAndRequiresSecretWhenActive() {
        var properties = new BotProtectionProperties("OFF", "secret", "https://example.test/siteverify", 1000, 2000,
                "main_contact=enforce, tenant_lead=OBSERVE");

        assertEquals(BotProtectionProperties.Mode.ENFORCE, properties.modeFor("main_contact"));
        assertEquals(BotProtectionProperties.Mode.OBSERVE, properties.modeFor("tenant_lead"));
        assertEquals(BotProtectionProperties.Mode.OFF, properties.modeFor("event_register"));
        assertThrows(IllegalStateException.class, () -> new BotProtectionProperties(
                "OFF", "", "https://example.test/siteverify", 1000, 2000, "main_contact=ENFORCE"));
    }

    @Test
    void rejectsMalformedActionModes() {
        for (String bad : new String[]{"main_contact", "main_contact=MAYBE", "Bad Name=ENFORCE"}) {
            assertThrows(IllegalStateException.class, () -> new BotProtectionProperties(
                    "OFF", "secret", "https://example.test/siteverify", 1000, 2000, bad));
        }
    }

    private static BotProtectionProperties properties(String mode, String secret, long connectMs, long readMs) {
        return new BotProtectionProperties(mode, secret, "https://example.test/siteverify", connectMs, readMs);
    }
}
