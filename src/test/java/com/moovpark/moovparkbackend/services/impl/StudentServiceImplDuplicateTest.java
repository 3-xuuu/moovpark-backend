package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplDuplicateTest {

    @Mock StudentRepository studentRepository;
    @InjectMocks StudentServiceImpl service;

    private static final LocalDate DOB = LocalDate.of(2020, 3, 3);

    private StudentCreateRequest request(String name, LocalDate dob, Boolean confirm) {
        return new StudentCreateRequest(name, null, dob, null, 11874, null, null, null, null, null, null, null,
                null, null, confirm);
    }

    private Student existing() {
        Student s = new Student();
        s.setId(12637);
        s.setFullName("Nguyen Van A");
        s.setDateOfBirth(DOB);
        return s;
    }

    @Test
    void sameParentNameAndBirthDateIsConflict() {
        when(studentRepository.findByParentId(11874)).thenReturn(List.of(existing()));
        assertThrows(ConflictException.class, () -> service.assertNotDuplicate(11874, request("  nguyen  van a ", DOB, null)));
    }

    @Test
    void confirmDuplicateAllowsCreation() {
        assertDoesNotThrow(() -> service.assertNotDuplicate(11874, request("Nguyen Van A", DOB, true)));
    }

    @Test
    void differentBirthDateIsNotDuplicate() {
        when(studentRepository.findByParentId(11874)).thenReturn(List.of(existing()));
        assertDoesNotThrow(() -> service.assertNotDuplicate(11874, request("Nguyen Van A", DOB.plusYears(1), null)));
    }
}
