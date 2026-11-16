package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.CenterHolidayRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TC-B-04: thêm ngày nghỉ phải cho biết các buổi đang xếp lịch rơi vào ngày đó để trung tâm xử lý. */
class HolidayAffectedSessionsTest {

    private final ClassScheduleRepository schedules = mock(ClassScheduleRepository.class);
    private final HolidayCalendarService service =
            new HolidayCalendarService(mock(CenterHolidayRepository.class), schedules);

    private ClassSchedule session(int id, ScheduleStatus status) {
        ClassSchedule s = new ClassSchedule();
        s.setId(id);
        s.setStatus(status);
        return s;
    }

    @Test
    void onlyScheduledSessionsOnThatDateAreReported() {
        LocalDate day = LocalDate.of(2026, 11, 15);
        when(schedules.findByPartnerIdAndDateBetween(56, day, day)).thenReturn(List.of(
                session(1746, ScheduleStatus.SCHEDULED), session(1747, ScheduleStatus.CANCELLED)));

        assertThat(service.affectedSessionIds(56, day)).containsExactly(1746);
    }
}
