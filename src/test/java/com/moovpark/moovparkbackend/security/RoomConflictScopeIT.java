package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.services.ScheduleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TC-A-10: trùng phòng chỉ tính trong cùng một trung tâm (gốc + chi nhánh). */
class RoomConflictScopeIT extends RoleAuditTestSupport {

    private static final LocalTime FROM = LocalTime.of(18, 0);
    private static final LocalTime TO = LocalTime.of(19, 0);

    @Autowired ScheduleService scheduleService;

    private ClassEntity classInRoom(Partner node) {
        ClassEntity clazz = classOf(node);
        clazz.setRoom("R1");
        return classRepository.save(clazz);
    }

    @Test
    @DisplayName("Cùng tên phòng ở trung tâm khác không phải trùng lịch; trong cùng trung tâm thì vẫn trùng")
    void roomNamesAreScopedToTheTenant() {
        Partner a = rootCenter("RoomA");
        Partner b = rootCenter("RoomB");
        LocalDate day = LocalDate.of(2031, 3, 3);
        ClassEntity busy = classInRoom(a);
        ClassSchedule session = new ClassSchedule();
        session.setClassId(busy.getId());
        session.setPartnerId(a.getId());
        session.setDate(day);
        session.setStartTime(FROM);
        session.setEndTime(TO);
        session.setRoom("R1");
        session.setStatus(ScheduleStatus.SCHEDULED);
        classScheduleRepository.save(session);

        ClassEntity otherTenant = classInRoom(b);
        ClassEntity sameRoot = classInRoom(a);
        ClassEntity branch = classInRoom(branchOf(a, "RoomA1"));

        assertFalse(scheduleService.hasConflict(null, otherTenant.getId(), day, FROM, TO));
        assertTrue(scheduleService.hasConflict(null, sameRoot.getId(), day, FROM, TO));
        assertTrue(scheduleService.hasConflict(null, branch.getId(), day, FROM, TO));
    }
}
