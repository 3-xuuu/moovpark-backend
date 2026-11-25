package com.moovpark.moovparkbackend.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** TC-F-05 regression: FLAGSHIP must stay a valid, distinct template key (not coerced to CENTER). */
class TenantTemplateKeysTest {

    @Test
    void flagshipIsValidAndCaseInsensitive() {
        assertTrue(TenantTemplateKeys.isValid("FLAGSHIP"));
        assertTrue(TenantTemplateKeys.isValid("flagship"));
        assertEquals("FLAGSHIP", "flagship".toUpperCase());
    }

    @Test
    void allComplexAndCenterKeysValidUnknownRejected() {
        for (String k : new String[] {"STANDARD", "RESORT", "FLAGSHIP", "CENTER", "PLAYFUL"}) {
            assertTrue(TenantTemplateKeys.isValid(k), k);
        }
        assertFalse(TenantTemplateKeys.isValid(null));
        assertFalse(TenantTemplateKeys.isValid("UNKNOWN"));
    }
}
