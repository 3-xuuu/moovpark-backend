package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.RegistrationRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AppClassBrowseWaitlistPositionTest {

    private RegistrationRequest reg(int id) {
        RegistrationRequest r = new RegistrationRequest();
        r.setId(id);
        return r;
    }

    @Test
    void positionIsOneBasedInQueueOrder() {
        var queue = List.of(reg(5), reg(9), reg(7));
        assertEquals(1, AppClassBrowseServiceImpl.waitlistPosition(queue, 5));
        assertEquals(3, AppClassBrowseServiceImpl.waitlistPosition(queue, 7));
    }

    @Test
    void notInQueueHasNoPosition() {
        assertNull(AppClassBrowseServiceImpl.waitlistPosition(List.of(reg(5)), 99));
    }
}
