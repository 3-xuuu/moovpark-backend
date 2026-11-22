package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.services.GuardianAccessService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-B-12: điểm danh xong phụ huynh (và người giám hộ phụ được nhận tin) phải nhận thông báo. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AttendanceParentNotificationTest {

    @Mock NotificationService notificationService;
    @Mock TenantLanguageService tenantLanguageService;
    @Mock ParentRepository parentRepository;
    @Mock ClassRepository classRepository;
    @Mock GuardianAccessService guardianAccess;
    @InjectMocks AttendanceServiceImpl service;

    private Student student;
    private ClassSchedule schedule;

    @BeforeEach
    void setUp() {
        student = new Student();
        student.setId(5);
        student.setFullName("Nguyen Van A");
        student.setParentId(7);
        student.setRootTenantId(1);
        schedule = new ClassSchedule();
        schedule.setId(100);
        schedule.setClassId(30);
        schedule.setDate(LocalDate.of(2026, 11, 16));
        ClassEntity c = new ClassEntity();
        c.setClassName("Little Stars");
        when(classRepository.findById(30)).thenReturn(Optional.of(c));
        when(tenantLanguageService.uiLangFor(1)).thenReturn("en");
        when(guardianAccess.noticeRecipientParentIds(student)).thenReturn(List.of(7, 8));
        Parent p7 = new Parent();
        p7.setId(7);
        p7.setUserId(70);
        Parent p8 = new Parent();
        p8.setId(8);
        p8.setUserId(80);
        when(parentRepository.findById(7)).thenReturn(Optional.of(p7));
        when(parentRepository.findById(8)).thenReturn(Optional.of(p8));
    }

    @Test
    void newAbsentRecordNotifiesBothGuardians() {
        service.notifyParentsOfAttendance(schedule, student, null, AttendanceStatus.ABSENT);
        verify(notificationService).notifyParentUser(eq(1), eq(70), anyString(), contains("Nguyen Van A"), any());
        verify(notificationService).notifyParentUser(eq(1), eq(80), anyString(), contains("Little Stars"), any());
    }

    @Test
    void attendanceNoticeCarriesDeepLinkToTheSession() {
        service.notifyParentsOfAttendance(schedule, student, null, AttendanceStatus.ABSENT);
        verify(notificationService).notifyParentUser(eq(1), eq(70), anyString(), anyString(),
                eq("/attendance?studentId=5&scheduleId=100"));
    }

    @Test
    void unchangedStatusDoesNotNotifyAgain() {
        service.notifyParentsOfAttendance(schedule, student, AttendanceStatus.PRESENT, AttendanceStatus.PRESENT);
        verify(notificationService, never()).notifyParentUser(any(), any(), any(), any(), any());
    }

    @Test
    void leaveStatusesAreNotAnnouncedAsAttendance() {
        service.notifyParentsOfAttendance(schedule, student, null, AttendanceStatus.LEAVE_APPROVED);
        verify(notificationService, never()).notifyParentUser(any(), any(), any(), any(), any());
    }
}
