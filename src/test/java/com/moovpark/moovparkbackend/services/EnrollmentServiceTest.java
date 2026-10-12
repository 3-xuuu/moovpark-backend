package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.EnrollmentEventRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** docs/VONG_DOI_HOC_VIEN_PLAN.md N1b: mọi chuyển trạng thái ghi danh đi qua EnrollmentService. */
class EnrollmentServiceTest {

    private static final int STUDENT = 5;
    private static final int CLASS = 20;

    private StudentClassRepository studentClassRepository;
    private EnrollmentEventRepository eventRepository;
    private StudentRepository studentRepository;
    private EnrollmentService service;
    private Student student;

    @BeforeEach
    void setUp() {
        studentClassRepository = mock(StudentClassRepository.class);
        eventRepository = mock(EnrollmentEventRepository.class);
        studentRepository = mock(StudentRepository.class);
        service = new EnrollmentService(studentClassRepository, eventRepository, studentRepository);
        student = new Student();
        student.setStatus(StudentStatus.CURRENTLY_STUDYING);
        when(studentRepository.findById(STUDENT)).thenReturn(Optional.of(student));
        when(studentClassRepository.save(any(StudentClass.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private StudentClass row(EnrollmentStatus status) {
        return StudentClass.builder().studentId(STUDENT).classId(CLASS)
                .registrationDate(LocalDateTime.now().minusDays(30)).status(status).build();
    }

    private EnrollmentEvent lastEvent() {
        ArgumentCaptor<EnrollmentEvent> captor = ArgumentCaptor.forClass(EnrollmentEvent.class);
        verify(eventRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void enroll_firstTime_createsTheRow_logsIt_andMakesTheStudentStudying() {
        student.setStatus(StudentStatus.FINISH);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.empty());

        boolean changed = service.enroll(STUDENT, CLASS, 77, 3);

        assertThat(changed).isTrue();
        ArgumentCaptor<StudentClass> saved = ArgumentCaptor.forClass(StudentClass.class);
        verify(studentClassRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(saved.getValue().getRegistrationRequestId()).isEqualTo(77);
        EnrollmentEvent event = lastEvent();
        assertThat(event.getEventType()).isEqualTo(EnrollmentEvent.ENROLLED);
        assertThat(event.getToStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(event.getActorUserId()).isEqualTo(3);
        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
    }

    @Test
    void enroll_aWithdrawnRow_isReopened_notDuplicated() {
        var withdrawn = row(EnrollmentStatus.WITHDRAWN);
        withdrawn.withdraw("moved");
        student.setStatus(StudentStatus.NO_LONGER_STUDYING);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(withdrawn));

        boolean changed = service.enroll(STUDENT, CLASS, 88, null);

        assertThat(changed).isTrue();
        assertThat(withdrawn.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(withdrawn.isWithdrawn()).isFalse();
        assertThat(withdrawn.getEndDate()).isNull();
        assertThat(withdrawn.getStatusReason()).isNull();
        assertThat(withdrawn.getRegistrationRequestId()).isEqualTo(88);
        EnrollmentEvent event = lastEvent();
        assertThat(event.getEventType()).isEqualTo(EnrollmentEvent.RE_ENROLLED);
        assertThat(event.getFromStatus()).isEqualTo(EnrollmentStatus.WITHDRAWN);
        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
    }

    @Test
    void enroll_alreadyActive_isANoOp() {
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS))
                .thenReturn(Optional.of(row(EnrollmentStatus.ACTIVE)));

        assertThat(service.enroll(STUDENT, CLASS, 1, null)).isFalse();

        verify(studentClassRepository, never()).save(any());
        verifyNoInteractions(eventRepository);
    }

    @Test
    void withdraw_recordsTheReasonAndTheDates_butLeavesTheStudentStatusAlone() {
        var active = row(EnrollmentStatus.ACTIVE);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(active));

        boolean changed = service.withdraw(STUDENT, CLASS, "Moved abroad", 9);

        assertThat(changed).isTrue();
        assertThat(active.isWithdrawn()).isTrue();
        assertThat(active.getStatusReason()).isEqualTo("Moved abroad");
        assertThat(active.getEndDate()).isNotNull();
        EnrollmentEvent event = lastEvent();
        assertThat(event.getEventType()).isEqualTo(EnrollmentEvent.WITHDRAWN);
        assertThat(event.getReason()).isEqualTo("Moved abroad");
        // Rút lớp không tự đổi trạng thái học viên: đổi sang "đã nghỉ" sẽ khoá phụ huynh khỏi app (cổng đăng nhập chỉ mở
        // cho con "đang học" / "chờ ghi danh") đúng lúc họ cần xem kết quả huỷ.
        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
        verify(studentRepository, never()).save(any());
    }

    @Test
    void withdraw_missingOrAlreadyWithdrawn_isANoOp() {
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.empty());
        assertThat(service.withdraw(STUDENT, CLASS, "x", null)).isFalse();

        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS))
                .thenReturn(Optional.of(row(EnrollmentStatus.WITHDRAWN)));
        assertThat(service.withdraw(STUDENT, CLASS, "x", null)).isFalse();

        verifyNoInteractions(eventRepository);
    }

    @Test
    void restore_reopensAMistakenWithdrawal_andLogsItAsRestored() {
        var withdrawn = row(EnrollmentStatus.ACTIVE);
        withdrawn.withdraw("by mistake");
        student.setStatus(StudentStatus.NO_LONGER_STUDYING);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(withdrawn));

        assertThat(service.restore(STUDENT, CLASS, 4)).isTrue();

        assertThat(withdrawn.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
        assertThat(lastEvent().getEventType()).isEqualTo(EnrollmentEvent.RESTORED);
        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
    }
}
