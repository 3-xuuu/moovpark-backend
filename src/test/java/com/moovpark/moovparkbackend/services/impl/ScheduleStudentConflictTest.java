package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.when;

/** TC-B-03: học viên học hai lớp có buổi trùng giờ thì xếp buổi mới phải báo xung đột. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduleStudentConflictTest {

    @Mock ClassScheduleRepository scheduleRepository;
    @Mock ClassRepository classRepository;
    @InjectMocks ScheduleServiceImpl service;

    private static final LocalDate DAY = LocalDate.of(2026, 11, 16);
    private static final LocalTime FROM = LocalTime.of(13, 30);
    private static final LocalTime TO = LocalTime.of(14, 0);

    @Test
    void sharedStudentWithAnOverlappingClassIsAConflict() {
        when(scheduleRepository.existsConflict(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(scheduleRepository.existsStudentConflict(67, DAY, FROM, TO, null)).thenReturn(true);
        assertTrue(service.hasConflict(106, 67, DAY, FROM, TO));
    }

    @Test
    void noTeacherNorStudentOverlapIsFree() {
        when(scheduleRepository.existsConflict(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(scheduleRepository.existsStudentConflict(67, DAY, FROM, TO, null)).thenReturn(false);
        assertFalse(service.hasConflict(106, 67, DAY, FROM, TO));
    }

    @Test
    void defaultMethodUsesZeroAsNoExcludedSessionAndScheduledStatus() {
        doCallRealMethod().when(scheduleRepository).existsStudentConflict(any(), any(), any(), any(), any());
        when(scheduleRepository.countStudentOverlap(67, DAY, FROM, TO, 0, ScheduleStatus.SCHEDULED)).thenReturn(1L);
        assertTrue(scheduleRepository.existsStudentConflict(67, DAY, FROM, TO, null));
    }

    /** TC-B-03: hai lớp dùng chung một phòng không được có buổi trùng giờ. */
    @Test
    void sameRoomAtTheSameTimeIsAConflict() {
        ClassEntity c = new ClassEntity();
        c.setRoom("P101");
        when(classRepository.findById(67)).thenReturn(Optional.of(c));
        when(scheduleRepository.existsConflict(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(scheduleRepository.existsStudentConflict(any(), any(), any(), any(), any())).thenReturn(false);
        when(scheduleRepository.existsRoomConflict(67, "P101", DAY, FROM, TO, null)).thenReturn(true);
        assertTrue(service.hasConflict(106, 67, DAY, FROM, TO));
    }

    @Test
    void classWithoutARoomNeverRaisesARoomConflict() {
        ClassEntity c = new ClassEntity();
        when(classRepository.findById(67)).thenReturn(Optional.of(c));
        when(scheduleRepository.existsConflict(any(), any(), any(), any(), any(), any())).thenReturn(false);
        when(scheduleRepository.existsStudentConflict(any(), any(), any(), any(), any())).thenReturn(false);
        assertFalse(service.hasConflict(106, 67, DAY, FROM, TO));
    }
}
