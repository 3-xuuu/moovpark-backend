package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Retest production 16/11 (TC-C-12/TC-H-08): một lần quét cổng trừ 5 session vì mọi buổi cùng ngày đều bị điểm danh.
 * Chỉ MỘT buổi được chọn cho mỗi lần quét.
 */
class MoovPassScanScheduleTest {

    private static ClassSchedule session(int id, String start, String end, ScheduleStatus status) {
        ClassSchedule s = new ClassSchedule();
        s.setId(id);
        s.setStartTime(LocalTime.parse(start));
        s.setEndTime(LocalTime.parse(end));
        s.setStatus(status);
        return s;
    }

    private static final List<ClassSchedule> DAY = List.of(
            session(1, "08:00", "09:30", ScheduleStatus.SCHEDULED),
            session(2, "13:00", "14:30", ScheduleStatus.SCHEDULED),
            session(3, "18:00", "19:30", ScheduleStatus.SCHEDULED));

    private static Integer pick(List<ClassSchedule> day, String now, Set<Integer> attended) {
        ClassSchedule s = MoovPassServiceImpl.pickScheduleForScan(day, LocalTime.parse(now), attended);
        return s == null ? null : s.getId();
    }

    @Test
    void picksTheSessionInProgress() {
        assertThat(pick(DAY, "13:10", Set.of())).isEqualTo(2);
    }

    @Test
    void picksTheNextUpcomingSessionWhenNoneIsRunning() {
        assertThat(pick(DAY, "12:30", Set.of())).isEqualTo(2);
    }

    @Test
    void picksTheLastEndedSessionAfterTheDayIsOver() {
        assertThat(pick(DAY, "21:00", Set.of())).isEqualTo(3);
    }

    @Test
    void skipsSessionsTheStudentAlreadyAttended() {
        assertThat(pick(DAY, "13:10", Set.of(2))).isEqualTo(3);
    }

    @Test
    void cancelledSessionsNeverCount() {
        List<ClassSchedule> day = List.of(
                session(1, "08:00", "09:30", ScheduleStatus.CANCELLED),
                session(2, "13:00", "14:30", ScheduleStatus.SCHEDULED));
        assertThat(pick(day, "08:30", Set.of())).isEqualTo(2);
        assertThat(pick(List.of(session(9, "08:00", "09:30", ScheduleStatus.CANCELLED)), "08:30", Set.of())).isNull();
    }

    @Test
    void allSessionsAlreadyAttendedStillResolvesToOneSession() {
        assertThat(pick(DAY, "13:10", Set.of(1, 2, 3))).isEqualTo(2);
    }
}
