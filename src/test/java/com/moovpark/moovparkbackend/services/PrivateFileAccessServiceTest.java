package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrivateFileAccessServiceTest {

    private final AttachmentRepository attachments = mock(AttachmentRepository.class);
    private final AssignmentRepository assignments = mock(AssignmentRepository.class);
    private final AssignmentSubmissionRepository submissions = mock(AssignmentSubmissionRepository.class);
    private final ClassScheduleRepository schedules = mock(ClassScheduleRepository.class);
    private final StudentClassRepository studentClasses = mock(StudentClassRepository.class);
    private final PrivateFileAccessService service =
            new PrivateFileAccessService(attachments, assignments, submissions, schedules, studentClasses);
    private final UUID token = UUID.randomUUID();

    private static CallerContext parent(List<Integer> students) {
        return new CallerContext(CallerContext.Persona.PARENT, null, null, false, null, null, false,
                null, null, List.of(), null, 9, students);
    }

    private Attachment attachment(AttachableType type, int id) {
        return Attachment.builder().attachableType(type).attachableId(id)
                .fileUrl("/api/files/private/" + token).build();
    }

    @Test
    void parentCanOpenAssignmentFileOfAClassTheirChildAttends() {
        when(attachments.findByFileUrl("/api/files/private/" + token))
                .thenReturn(List.of(attachment(AttachableType.ASSIGNMENT, 3)));
        Assignment a = new Assignment();
        a.setClassScheduleId(33);
        when(assignments.findById(3)).thenReturn(Optional.of(a));
        ClassSchedule sch = new ClassSchedule();
        sch.setClassId(5);
        when(schedules.findById(33)).thenReturn(Optional.of(sch));
        when(studentClasses.existsByStudentIdAndClassId(100, 5)).thenReturn(true);

        assertThat(service.parentMayRead(parent(List.of(100)), token)).isTrue();
    }

    @Test
    void parentCannotOpenAssignmentFileOfAClassTheirChildDoesNotAttend() {
        when(attachments.findByFileUrl("/api/files/private/" + token))
                .thenReturn(List.of(attachment(AttachableType.ASSIGNMENT, 3)));
        Assignment a = new Assignment();
        a.setClassScheduleId(33);
        when(assignments.findById(3)).thenReturn(Optional.of(a));
        ClassSchedule sch = new ClassSchedule();
        sch.setClassId(5);
        when(schedules.findById(33)).thenReturn(Optional.of(sch));

        assertThat(service.parentMayRead(parent(List.of(100)), token)).isFalse();
    }

    @Test
    void parentCanOpenOnlyTheirOwnChildSubmission() {
        when(attachments.findByFileUrl("/api/files/private/" + token))
                .thenReturn(List.of(attachment(AttachableType.SUBMISSION, 4)));
        AssignmentSubmission s = new AssignmentSubmission();
        s.setStudentId(100);
        when(submissions.findById(4)).thenReturn(Optional.of(s));

        assertThat(service.parentMayRead(parent(List.of(100)), token)).isTrue();
        assertThat(service.parentMayRead(parent(List.of(200)), token)).isFalse();
    }

    @Test
    void unknownTokenOrNonParentIsDenied() {
        assertThat(service.parentMayRead(parent(List.of(100)), token)).isFalse();
        CallerContext teacher = new CallerContext(CallerContext.Persona.TEACHER, 1, 1, false, null, null, false,
                null, null, List.of(), null, null, List.of());
        assertThat(service.parentMayRead(teacher, token)).isFalse();
    }
}
