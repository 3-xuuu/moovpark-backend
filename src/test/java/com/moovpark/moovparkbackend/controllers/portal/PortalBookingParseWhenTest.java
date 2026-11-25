package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** TC-H-17: a meeting time must not be silently replaced by "now". */
class PortalBookingParseWhenTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 12, 0);

    @Test
    void zonedAndLocalFutureTimesAreKept() {
        assertEquals(LocalDateTime.of(2026, 11, 26, 3, 0), PortalBookingController.parseWhen("2026-11-26T10:00:00+07:00", NOW));
        assertEquals(LocalDateTime.of(2026, 11, 26, 10, 0), PortalBookingController.parseWhen("2026-11-26T10:00", NOW));
        assertEquals(LocalDateTime.of(2026, 11, 26, 10, 0), PortalBookingController.parseWhen("2026-11-26T10:00:00Z", NOW));
    }

    @Test
    void blankMeansNow() {
        assertEquals(NOW, PortalBookingController.parseWhen(null, NOW));
        assertEquals(NOW, PortalBookingController.parseWhen("  ", NOW));
    }

    @Test
    void garbageAndPastTimesAreRejected() {
        assertThrows(BusinessException.class, () -> PortalBookingController.parseWhen("nope", NOW));
        assertThrows(BusinessException.class, () -> PortalBookingController.parseWhen("2020-01-01T10:00", NOW));
        assertThrows(BusinessException.class, () -> PortalBookingController.parseWhen("2026-11-23T11:00:00Z", NOW));
    }

    @Test
    void smallClockSkewIsToleratedButNotMuchMore() {
        assertEquals(LocalDateTime.of(2026, 11, 23, 11, 46), PortalBookingController.parseWhen("2026-11-23T11:46:00Z", NOW)); // 14 min behind
        assertThrows(BusinessException.class, () -> PortalBookingController.parseWhen("2026-11-23T11:44:00Z", NOW));           // 16 min behind
    }
}
