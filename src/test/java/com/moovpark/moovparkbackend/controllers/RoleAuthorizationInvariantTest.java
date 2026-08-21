package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.security.Endpoints;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RoleAuthorizationInvariantTest {

    private static final String REPORT_TEMPLATE_WRITE_ROLES =
            "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";

    private static final Set<String> REPORT_TEMPLATE_WRITE_METHODS = Set.of(
            "createTemplate",
            "updateTemplate",
            "deleteTemplate",
            "createStructured",
            "updateStructured"
    );

    @Test
    void reportTemplateWritesExcludeReceptionAndSales() {
        var guardedMethods = Arrays.stream(ReportTemplateController.class.getDeclaredMethods())
                .filter(method -> REPORT_TEMPLATE_WRITE_METHODS.contains(method.getName()))
                .toList();

        assertEquals(REPORT_TEMPLATE_WRITE_METHODS.size(), guardedMethods.size());
        guardedMethods.forEach(method -> {
            var guard = method.getAnnotation(PreAuthorize.class);
            assertNotNull(guard, method.getName() + " must have a role guard");
            assertEquals(REPORT_TEMPLATE_WRITE_ROLES, guard.value(), method.getName());
        });
    }

    @Test
    void leadRoutesAreNotPartOfTheAllStaffRouteGroup() {
        var staffRoutes = Set.of(Endpoints.STAFF_ROUTES);

        Arrays.stream(Endpoints.LEAD_ROUTES).forEach(route ->
                assertFalse(staffRoutes.contains(route), route + " must keep the SALES-only gate"));
    }
}
