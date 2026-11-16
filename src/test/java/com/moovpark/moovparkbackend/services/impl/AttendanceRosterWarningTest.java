package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.AttendanceRequest;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AttendanceRosterWarningTest {

    @Mock ClassScheduleRepository scheduleRepository;
    @Mock StudentClassRepository studentClassRepository;
    @InjectMocks AttendanceServiceImpl service;

    private ClassSchedule schedule(int id, int classId) {
        ClassSchedule s = new ClassSchedule();
        s.setId(id);
        s.setClassId(classId);
        return s;
    }

    @Test
    void reportsActiveStudentsMissingFromTheSubmittedRoster() {
        when(scheduleRepository.findById(1)).thenReturn(Optional.of(schedule(1, 30)));
        when(studentClassRepository.findStudentIdsByClassIdAndStatusIn(eq(30), any(Collection.class)))
                .thenReturn(List.of(10, 11, 12));

        var missing = service.missingRoster(List.of(new AttendanceRequest(1, 10, "PRESENT", null)));

        assertThat(missing).isEqualTo(Map.of(1, List.of(11, 12)));
    }

    @Test
    void completeRosterHasNoWarning() {
        when(scheduleRepository.findById(1)).thenReturn(Optional.of(schedule(1, 30)));
        when(studentClassRepository.findStudentIdsByClassIdAndStatusIn(eq(30), any(Collection.class)))
                .thenReturn(List.of(10, 11));

        var missing = service.missingRoster(List.of(
                new AttendanceRequest(1, 10, "PRESENT", null), new AttendanceRequest(1, 11, "ABSENT", null)));

        assertThat(missing).isEmpty();
    }
}
