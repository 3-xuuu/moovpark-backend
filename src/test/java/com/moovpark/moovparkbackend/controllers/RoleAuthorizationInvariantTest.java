package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.security.Endpoints;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class RoleAuthorizationInvariantTest {

    private static final String UPLOAD_ROLES =
            "hasAnyRole('SYSTEM_ADMIN','CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','HR','ACCOUNTANT')";

    private static final String REPORT_TEMPLATE_WRITE_ROLES =
            "hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')";

    private static final String ACADEMIC_WRITE_ROLES =
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')";

    private static final Set<String> REPORT_TEMPLATE_WRITE_METHODS = Set.of(
            "createTemplate",
            "updateTemplate",
            "deleteTemplate",
            "createStructured",
            "updateStructured",
            "updateSkillMappings",
            "generateSkillSuggestions",
            "listSkillSuggestions",
            "reviewSkillSuggestions"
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

    @Test
    void sensitiveBusinessRoutesAreNotPartOfTheAllStaffGroups() {
        var broadRoutes = new java.util.HashSet<String>();
        broadRoutes.addAll(Set.of(Endpoints.STAFF_ROUTES));
        broadRoutes.addAll(Set.of(Endpoints.STAFF_ONLY_ROUTES));

        java.util.stream.Stream.of(
                        Endpoints.CORE_SCHOOL_ROUTES,
                        Endpoints.CURRICULUM_ROUTES,
                        Endpoints.TENANT_FINANCE_ROUTES,
                        Endpoints.TENANT_CONTENT_ROUTES,
                        Endpoints.REGISTRATION_RECEPTION_ROUTES)
                .flatMap(Arrays::stream)
                .forEach(route -> assertFalse(broadRoutes.contains(route),
                        route + " must keep its feature-specific role gate"));
    }

    @Test
    void academicMutationsExcludeReceptionAndSalesAtClassBoundary() {
        var guard = AcademicController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertEquals(ACADEMIC_WRITE_ROLES, guard.value());
    }

    @Test
    void systemAdminCanUploadPlatformAcademyAssets() {
        var guard = UploadController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertEquals(UPLOAD_ROLES, guard.value());
    }

    @Test
    void eventScannerRoleIsAllowedButSalesAndAcademicAreExcluded() {
        var guard = EventCheckInController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertEquals("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','GATE_SCANNER')", guard.value());
    }

    @Test
    void moovPassScannerReadsExcludeUnrelatedStaffRoles() {
        assertArrayEquals(
                new String[]{"CENTER", "COMPLEX", "PARTNER", "RECEPTION", "GATE_SCANNER"},
                Endpoints.SCANNER_ROLES);
    }

    @Test
    void appClassRegistrationIsParentOnly() throws NoSuchMethodException {
        var method = AppRegistrationController.class.getDeclaredMethod(
                "registerClass",
                com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.ClassRegistrationRequest.class,
                com.moovpark.moovparkbackend.models.User.class);
        var guard = method.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertEquals("hasRole('PARENT')", guard.value());
    }

    @Test
    void accountantCanReachPayrollBeforeServiceLevelScopeChecks() {
        assertFalse(Arrays.stream(Endpoints.STAFF_ROLES).noneMatch("ACCOUNTANT"::equals));
        assertFalse(Arrays.stream(Endpoints.STAFF_ROUTES)
                .noneMatch("/api/partner/payroll/**"::equals));
    }

    @Test
    void migrationCenterIsRestrictedToTenantRootOwners() {
        var guard = MigrationController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertEquals("hasAnyRole('CENTER','COMPLEX')", guard.value());
    }
}
