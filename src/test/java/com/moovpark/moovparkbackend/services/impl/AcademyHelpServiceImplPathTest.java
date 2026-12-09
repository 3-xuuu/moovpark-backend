package com.moovpark.moovparkbackend.services.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AcademyHelpServiceImplPathTest {

    @Test
    void dashboardLessonDoesNotLeakIntoEveryAdminScreen() {
        assertTrue(AcademyHelpServiceImpl.matchesPath("/admin", "/admin"));
        assertFalse(AcademyHelpServiceImpl.matchesPath("/admin/students", "/admin"));
        assertFalse(AcademyHelpServiceImpl.matchesPath("/admin/classes", "/admin"));
    }

    @Test
    void subScreenMatchesItsChildrenButNotSiblingPrefix() {
        assertTrue(AcademyHelpServiceImpl.matchesPath("/admin/classes", "/admin/classes"));
        assertTrue(AcademyHelpServiceImpl.matchesPath("/admin/classes/42/edit", "/admin/classes"));
        assertFalse(AcademyHelpServiceImpl.matchesPath("/admin/classes-archive", "/admin/classes"));
    }

    @Test
    void queryAndHashAreIgnored() {
        assertTrue(AcademyHelpServiceImpl.matchesPath("/admin/transactions", "/admin/transactions?tab=shift"));
        assertTrue(AcademyHelpServiceImpl.matchesPath("/admin/notifications#top", "/admin/notifications"));
    }
}
