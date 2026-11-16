package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.repositories.AttendanceRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.GuardianAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-C-02: người giám hộ phụ có quyền xem phải thấy con đó ở danh sách con, điểm danh và lịch của portal. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SecondaryGuardianVisibilityTest {

    static final int GUARDIAN_PARENT = 11875;
    static final int OWNER_PARENT = 11874;

    @Mock StudentRepository studentRepository;
    @Mock GuardianAccessService guardianAccess;
    @Mock AttendanceRepository attendanceRepository;
    @Mock ClassScheduleRepository scheduleRepository;

    @InjectMocks ParentServiceImpl parentService;
    @InjectMocks AttendanceServiceImpl attendanceService;

    private Student own;
    private Student shared;

    @BeforeEach
    void setUp() {
        own = new Student();
        own.setId(12636);
        own.setParentId(GUARDIAN_PARENT);
        shared = new Student();
        shared.setId(12635);
        shared.setParentId(OWNER_PARENT);
        when(guardianAccess.viewableStudentIds(GUARDIAN_PARENT)).thenReturn(List.of(12636, 12635));
        when(studentRepository.findAllById(List.of(12636, 12635))).thenReturn(List.of(own, shared));
        when(studentRepository.findById(12635)).thenReturn(Optional.of(shared));
    }

    @Test
    void childrenListIncludesStudentsSharedByTheOtherGuardian() {
        var ids = parentService.listStudentsByParent(GUARDIAN_PARENT).stream().map(d -> d.id()).toList();
        assertThat(ids).containsExactlyInAnyOrder(12636, 12635);
    }

    @Test
    void attendanceOfASharedChildIsReadableWhenViewIsGranted() {
        when(guardianAccess.has(eq(GUARDIAN_PARENT), eq(shared), eq(GuardianAccessService.Right.VIEW))).thenReturn(true);
        when(attendanceRepository.findWithDetailsByStudentIdAndSessionDateBetweenOrderBySessionDateDesc(
                eq(12635), any(), any())).thenReturn(List.of());

        attendanceService.getAttendanceForParent(GUARDIAN_PARENT, 12635, LocalDate.now().minusDays(7), LocalDate.now());

        verify(attendanceRepository).findWithDetailsByStudentIdAndSessionDateBetweenOrderBySessionDateDesc(
                eq(12635), any(), any());
    }

    @Test
    void attendanceStaysForbiddenWithoutViewRight() {
        when(guardianAccess.has(eq(GUARDIAN_PARENT), eq(shared), eq(GuardianAccessService.Right.VIEW))).thenReturn(false);
        assertThrows(ForbiddenException.class, () -> attendanceService.getAttendanceForParent(
                GUARDIAN_PARENT, 12635, LocalDate.now().minusDays(7), LocalDate.now()));
    }
}
