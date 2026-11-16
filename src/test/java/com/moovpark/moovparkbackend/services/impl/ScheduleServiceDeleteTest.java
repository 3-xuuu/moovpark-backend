package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceDeleteTest {

    @Mock ClassScheduleRepository scheduleRepository;
    @InjectMocks ScheduleServiceImpl service;

    /** Buổi đã có điểm danh / check-in / bài tập / đơn nghỉ → FK chặn xóa: phải là 409 rõ nghĩa, không phải 500. */
    @Test
    void deleteScheduleStillReferencedReturnsConflictNotServerError() {
        ClassSchedule schedule = new ClassSchedule();
        when(scheduleRepository.findById(1780)).thenReturn(Optional.of(schedule));
        doThrow(new DataIntegrityViolationException("fk")).when(scheduleRepository).flush();

        assertThrows(ConflictException.class, () -> service.deleteSchedule(1780));
    }
}
