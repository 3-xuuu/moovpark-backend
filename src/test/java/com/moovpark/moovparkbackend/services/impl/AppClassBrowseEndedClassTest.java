package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.TenantClock;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TC-C-08: a class whose end date has passed is not offered for registration. */
class AppClassBrowseEndedClassTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    private static ClassEntity clazz(int id, LocalDate endDate) {
        return ClassEntity.builder().id(id).partnerId(1).className("C" + id).endDate(endDate).build();
    }

    @Test
    void endedClassesAreHiddenUnlessTheStudentAlreadyApplied() {
        var students = mock(StudentRepository.class);
        var classes = mock(ClassRepository.class);
        var registrations = mock(RegistrationRequestRepository.class);
        var clock = mock(TenantClock.class);
        Student student = new Student();
        student.setRootTenantId(1);
        when(students.findById(7)).thenReturn(Optional.of(student));
        when(clock.today(1)).thenReturn(TODAY);
        when(classes.findByPartnerId(1)).thenReturn(List.of(
                clazz(10, TODAY.minusDays(1)), clazz(11, TODAY), clazz(12, null), clazz(13, TODAY.minusDays(30))));
        RegistrationRequest applied = new RegistrationRequest();
        applied.setId(99);
        applied.setClassId(13);
        applied.setStatus(RegistrationStatus.PENDING);
        when(registrations.findByStudentId(7)).thenReturn(List.of(applied));

        var service = new AppClassBrowseServiceImpl(students, classes, mock(ClassTuitionPlanRepository.class),
                mock(StudentClassRepository.class), registrations, clock);

        assertThat(service.listOpenClassesForStudent(7)).extracting(c -> c.id()).containsExactly(11, 12, 13);
    }
}
