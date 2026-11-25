package com.moovpark.moovparkbackend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TC-I-09: /actuator/** is JWT-free only on an explicitly bound management port, never on the main port. */
class ManagementPortAccessTest {

    @Test
    void openOnlyOnTheDedicatedBoundManagementPort() {
        assertTrue(SecurityConfig.isManagementRequest(18081, 18081, "127.0.0.1", "/actuator/prometheus"));
        assertTrue(SecurityConfig.isManagementRequest(18081, 18081, "127.0.0.1", "/actuator/health/readiness"));
    }

    @Test
    void mainPortStaysProtected() {
        assertFalse(SecurityConfig.isManagementRequest(8080, 18081, "127.0.0.1", "/actuator/prometheus"));
    }

    @Test
    void notEnabledUnlessPortAndAddressAreBothConfigured() {
        assertFalse(SecurityConfig.isManagementRequest(8080, -1, "", "/actuator/prometheus"));       // default config
        assertFalse(SecurityConfig.isManagementRequest(18081, 18081, "", "/actuator/prometheus"));   // address forgotten
        assertFalse(SecurityConfig.isManagementRequest(18081, 18081, null, "/actuator/prometheus"));
    }

    @Test
    void managementPortDoesNotOpenApplicationPaths() {
        assertFalse(SecurityConfig.isManagementRequest(18081, 18081, "127.0.0.1", "/api/partners"));
        assertFalse(SecurityConfig.isManagementRequest(18081, 18081, "127.0.0.1", null));
    }
}
