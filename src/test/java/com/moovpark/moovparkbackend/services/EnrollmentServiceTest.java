package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.EnrollmentEvent;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.repositories.EnrollmentEventRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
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
    private com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private EnrollmentService service;
    private Student student;

    @BeforeEach
    void setUp() {
        studentClassRepository = mock(StudentClassRepository.class);
        eventRepository = mock(EnrollmentEventRepository.class);
        studentRepository = mock(StudentRepository.class);
        classRepository=mock(com.moovpark.moovparkbackend.repositories.ClassRepository.class);
        when(classRepository.findById(CLASS)).thenReturn(Optional.of(com.moovpark.moovparkbackend.models.ClassEntity.builder().id(CLASS).build()));
        service = new EnrollmentService(studentClassRepository, eventRepository, studentRepository,classRepository);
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

    @Test void cancellingClassRejectsNewEnrollmentAndFrozenReactivation() {
        var clazz=com.moovpark.moovparkbackend.models.ClassEntity.builder().id(CLASS).build();clazz.beginCancellation("reason",3);
        when(classRepository.findById(CLASS)).thenReturn(Optional.of(clazz));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.enroll(STUDENT,CLASS,null,3)).hasMessageContaining("being cancelled");
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT,CLASS)).thenReturn(Optional.of(row(EnrollmentStatus.FROZEN)));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.unfreeze(STUDENT,CLASS,3)).hasMessageContaining("being cancelled");
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT,CLASS)).thenReturn(Optional.of(row(EnrollmentStatus.ACTIVE)));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.freeze(STUDENT,CLASS,java.time.LocalDate.now().plusDays(1),"reason",3))
                .hasMessageContaining("Finish class cancellation");
        verify(studentClassRepository,never()).save(any());verifyNoInteractions(eventRepository);
    }

    @Test void cancellationDoesNotBlockWithdrawalOfExistingEnrollment() {
        var clazz=com.moovpark.moovparkbackend.models.ClassEntity.builder().id(CLASS).build();clazz.beginCancellation("reason",3);
        when(classRepository.findById(CLASS)).thenReturn(Optional.of(clazz));
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT,CLASS)).thenReturn(Optional.of(row(EnrollmentStatus.ACTIVE)));
        assertThat(service.withdraw(STUDENT,CLASS,"Cancellation",3)).isTrue();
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
    void withdraw_recordsTheReasonAndTheDates_andTheStudentWithNoClassLeftBecomesFormer() {
        var active = row(EnrollmentStatus.ACTIVE);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(active));
        when(studentClassRepository.findByStudentId(STUDENT)).thenReturn(List.of(active));

        boolean changed = service.withdraw(STUDENT, CLASS, "Moved abroad", 9);

        assertThat(changed).isTrue();
        assertThat(active.isWithdrawn()).isTrue();
        assertThat(active.getStatusReason()).isEqualTo("Moved abroad");
        assertThat(active.getEndDate()).isNotNull();
        EnrollmentEvent event = lastEvent();
        assertThat(event.getEventType()).isEqualTo(EnrollmentEvent.WITHDRAWN);
        assertThat(event.getReason()).isEqualTo("Moved abroad");
        // Trạng thái học viên tự suy từ ghi danh (luật 7): không còn lớp nào đang học và chưa hoàn thành lớp nào → "đã nghỉ".
        assertThat(student.getStatus()).isEqualTo(StudentStatus.NO_LONGER_STUDYING);
        verify(studentRepository).save(student);
    }

    @Test
    void withdraw_oneOfTwoClasses_keepsTheStudentStudying() {
        var leaving = row(EnrollmentStatus.ACTIVE);
        var staying = StudentClass.builder().studentId(STUDENT).classId(CLASS + 1)
                .registrationDate(LocalDateTime.now().minusDays(10)).status(EnrollmentStatus.ACTIVE).build();
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(leaving));
        when(studentClassRepository.findByStudentId(STUDENT)).thenReturn(List.of(leaving, staying));

        service.withdraw(STUDENT, CLASS, "x", null);

        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
        verify(studentRepository, never()).save(any());
    }

    @Test
    void deriveStatus_followsTheLiveFrozenCompletedOrderOfPrecedence() {
        var live = row(EnrollmentStatus.ACTIVE);
        var frozen = row(EnrollmentStatus.FROZEN);
        var withdrawn = row(EnrollmentStatus.WITHDRAWN);
        var completed = row(EnrollmentStatus.ACTIVE);
        completed.setCompletionResult(CompletionResult.COMPLETED);
        var notCompleted = row(EnrollmentStatus.ACTIVE);
        notCompleted.setCompletionResult(CompletionResult.NOT_COMPLETED);

        assertThat(EnrollmentService.deriveStatus(List.of(live, completed))).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
        assertThat(EnrollmentService.deriveStatus(List.of(frozen, completed))).isEqualTo(StudentStatus.TEMPORARILY_SUSPENDED);
        assertThat(EnrollmentService.deriveStatus(List.of(withdrawn, completed))).isEqualTo(StudentStatus.FINISH);
        // Một lớp đã xong vẫn là ghi danh ACTIVE: chỉ riêng việc đó không giữ học viên ở "đang học".
        assertThat(EnrollmentService.deriveStatus(List.of(completed))).isEqualTo(StudentStatus.FINISH);
        assertThat(EnrollmentService.deriveStatus(List.of(notCompleted))).isEqualTo(StudentStatus.NO_LONGER_STUDYING);
        assertThat(EnrollmentService.deriveStatus(List.of(withdrawn))).isEqualTo(StudentStatus.NO_LONGER_STUDYING);
    }

    @Test
    void refreshStudentStatus_aStudentWithoutAnyEnrollmentIsLeftAlone() {
        student.setStatus(StudentStatus.PENDING_ENROLLMENT);
        when(studentClassRepository.findByStudentId(STUDENT)).thenReturn(List.of());

        service.refreshStudentStatus(STUDENT);

        assertThat(student.getStatus()).isEqualTo(StudentStatus.PENDING_ENROLLMENT);
        verify(studentRepository, never()).save(any());
    }

    @Test
    void freeze_theOnlyClass_suspendsTheStudent_andUnfreezeBringsThemBack() {
        var active = row(EnrollmentStatus.ACTIVE);
        when(studentClassRepository.findByStudentIdAndClassId(STUDENT, CLASS)).thenReturn(Optional.of(active));
        when(studentClassRepository.findByStudentId(STUDENT)).thenReturn(List.of(active));

        assertThat(service.freeze(STUDENT, CLASS, java.time.LocalDate.now().plusDays(30), "ill", 1)).isTrue();
        assertThat(student.getStatus()).isEqualTo(StudentStatus.TEMPORARILY_SUSPENDED);

        assertThat(service.unfreeze(STUDENT, CLASS, 1)).isTrue();
        assertThat(student.getStatus()).isEqualTo(StudentStatus.CURRENTLY_STUDYING);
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
