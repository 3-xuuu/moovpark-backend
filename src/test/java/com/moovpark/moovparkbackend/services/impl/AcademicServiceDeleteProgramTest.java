package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.repositories.AcademicProgramRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Xóa chương trình còn khóa học phải bị chặn bằng 400, không để FK ném 500. */
@ExtendWith(MockitoExtension.class)
class AcademicServiceDeleteProgramTest {

    @Mock AcademicProgramRepository programRepository;
    @Mock CourseRepository courseRepository;
    @InjectMocks AcademicServiceImpl service;

    @Test
    @DisplayName("Chương trình còn khóa học → BusinessException PROGRAM_HAS_COURSES, không xóa")
    void programWithCoursesIsRejected() {
        AcademicProgram program = new AcademicProgram();
        when(programRepository.findByIdAndPartnerId(26, 56)).thenReturn(Optional.of(program));
        when(courseRepository.findByProgramId(26)).thenReturn(List.of(new Course()));

        assertThrows(BusinessException.class, () -> service.deleteProgram(26, 56));

        verify(programRepository, never()).delete(any());
    }
}
