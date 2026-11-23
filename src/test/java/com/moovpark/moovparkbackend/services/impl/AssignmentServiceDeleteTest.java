package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.services.FileService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AssignmentServiceDeleteTest {

    /** FK assignment_submissions.assignment_id không cascade: bài nộp phải bị xóa TRƯỚC bài tập, nếu không DELETE trả 500. */
    @Test
    void deleteAssignmentRemovesSubmissionsBeforeTheAssignment() {
        AssignmentRepository assignments = mock(AssignmentRepository.class);
        AssignmentSubmissionRepository submissions = mock(AssignmentSubmissionRepository.class);
        AttachmentRepository attachments = mock(AttachmentRepository.class);
        AssignmentServiceImpl service = new AssignmentServiceImpl(assignments, submissions, attachments,
                mock(StudentClassRepository.class), mock(FileService.class),
                mock(com.moovpark.moovparkbackend.services.PrivateFileService.class),
                mock(com.moovpark.moovparkbackend.repositories.ClassRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.ClassScheduleRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PartnerRepository.class),
                new ObjectMapper());
        Assignment assignment = new Assignment();
        AssignmentSubmission submission = new AssignmentSubmission();
        when(assignments.findById(12)).thenReturn(Optional.of(assignment));
        when(submissions.findByAssignmentId(12)).thenReturn(List.of(submission));

        service.deleteAssignment(12);

        InOrder order = inOrder(submissions, assignments);
        order.verify(submissions).deleteAll(any());
        order.verify(assignments).delete(assignment);
    }
}
