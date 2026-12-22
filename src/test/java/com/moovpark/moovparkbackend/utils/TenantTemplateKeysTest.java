package com.moovpark.moovparkbackend.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.moovpark.moovparkbackend.models.enums.PartnerType;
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

    @Test
    void eachAccountTypeOnlyGetsItsOwnGroup() {
        for (String k : new String[] {"STANDARD", "resort", "FLAGSHIP"}) {
            assertTrue(TenantTemplateKeys.isValidFor(PartnerType.COMPLEX, k), k);
            assertFalse(TenantTemplateKeys.isValidFor(PartnerType.CENTER, k), k);
        }
        for (String k : new String[] {"CENTER", "playful"}) {
            assertTrue(TenantTemplateKeys.isValidFor(PartnerType.CENTER, k), k);
            assertFalse(TenantTemplateKeys.isValidFor(PartnerType.COMPLEX, k), k);
        }
        assertFalse(TenantTemplateKeys.isValidFor(PartnerType.COMPLEX, null));
        assertFalse(TenantTemplateKeys.isValidFor(PartnerType.CENTER, "UNKNOWN"));
    }
}
