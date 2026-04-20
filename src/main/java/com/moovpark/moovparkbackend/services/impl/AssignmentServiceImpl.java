package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.AssignmentDetail;
import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.AssignmentSummary;
import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.AttachmentInfo;
import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.SubmissionSummary;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Assignment;
import com.moovpark.moovparkbackend.models.AssignmentSubmission;
import com.moovpark.moovparkbackend.models.Attachment;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.enums.AttachableType;
import com.moovpark.moovparkbackend.repositories.AssignmentRepository;
import com.moovpark.moovparkbackend.repositories.AssignmentSubmissionRepository;
import com.moovpark.moovparkbackend.repositories.AttachmentRepository;
import com.moovpark.moovparkbackend.services.AssignmentService;
import com.moovpark.moovparkbackend.services.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AssignmentServiceImpl implements AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final AssignmentSubmissionRepository submissionRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileService fileService;

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignments(Integer partnerId) {
        return assignmentRepository.findWithDetailsByPartnerId(partnerId).stream()
                .map(a -> {
                    int subCount = submissionRepository.findByAssignmentId(a.getId()).size();
                    ClassSchedule cs = a.getClassSchedule();
                    String className = cs != null && cs.getClassEntity() != null
                            ? cs.getClassEntity().getClassName() : null;
                    return new AssignmentSummary(
                            a.getId(), a.getTitle(),
                            a.getTeacher() != null ? a.getTeacher().getFullName() : null,
                            className,
                            a.getAssignedAt(), a.getDueAt(), subCount, a.getCreatedAt()
                    );
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AssignmentDetail getAssignment(Integer id) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found for ID: " + id));

        // Polymorphic attachments for assignment
        List<AttachmentInfo> assignmentAttachments = attachmentRepository
                .findByAttachableTypeAndAttachableId(AttachableType.ASSIGNMENT, id).stream()
                .map(this::toAttachmentInfo)
                .toList();

        // Submissions with their attachments
        List<SubmissionSummary> submissions = submissionRepository
                .findWithDetailsByAssignmentId(id).stream()
                .map(s -> {
                    List<AttachmentInfo> subAttachments = attachmentRepository
                            .findByAttachableTypeAndAttachableId(AttachableType.SUBMISSION, s.getId()).stream()
                            .map(this::toAttachmentInfo)
                            .toList();
                    return new SubmissionSummary(
                            s.getId(),
                            s.getStudent() != null ? s.getStudent().getFullName() : null,
                            s.getParent() != null ? s.getParent().getFullName() : null,
                            s.getTextAnswer(), s.getSubmittedAt(), subAttachments
                    );
                }).toList();

        ClassSchedule cs = assignment.getClassSchedule();
        String className = cs != null && cs.getClassEntity() != null
                ? cs.getClassEntity().getClassName() : null;

        return new AssignmentDetail(
                assignment.getId(), assignment.getTitle(), assignment.getDescription(),
                assignment.getClassScheduleId(), assignment.getTeacherId(),
                assignment.getTeacher() != null ? assignment.getTeacher().getFullName() : null,
                className,
                assignment.getAssignedAt(), assignment.getDueAt(),
                assignmentAttachments, submissions,
                assignment.getCreatedAt(), assignment.getUpdatedAt()
        );
    }

    @Override
    @Transactional
    public void deleteAssignment(Integer id) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found for ID: " + id));

        // WHY: Clean up all polymorphic attachments + physical files for assignment and its submissions
        cleanupAttachments(AttachableType.ASSIGNMENT, id);
        submissionRepository.findByAssignmentId(id).forEach(s ->
                cleanupAttachments(AttachableType.SUBMISSION, s.getId()));

        assignmentRepository.delete(assignment);
    }

    private void cleanupAttachments(AttachableType type, Integer entityId) {
        attachmentRepository.findByAttachableTypeAndAttachableId(type, entityId)
                .forEach(a -> fileService.deleteFile(a.getFileUrl()));
        attachmentRepository.deleteByAttachableTypeAndAttachableId(type, entityId);
    }

    private AttachmentInfo toAttachmentInfo(Attachment a) {
        return new AttachmentInfo(a.getId(), a.getFileUrl(), a.getFileType(), a.getDescription());
    }

    // ══════════════════════════════════════════════════════════════
    //                       [APP] Mobile Parent
    // ══════════════════════════════════════════════════════════════

    @Override
    @Transactional(readOnly = true)
    public List<AssignmentSummary> getAssignmentsByClassSchedules(List<Integer> classScheduleIds) {
        // WHY guard empty: JPA IN () với list rỗng có thể gây syntax error
        //      trên 1 số driver (SQL Server). Return sớm để an toàn.
        if (classScheduleIds == null || classScheduleIds.isEmpty()) {
            return Collections.emptyList();
        }

        return assignmentRepository.findWithDetailsByClassScheduleIdIn(classScheduleIds).stream()
                .map(a -> {
                    int subCount = submissionRepository.findByAssignmentId(a.getId()).size();
                    ClassSchedule cs = a.getClassSchedule();
                    String className = cs != null && cs.getClassEntity() != null
                            ? cs.getClassEntity().getClassName() : null;
                    return new AssignmentSummary(
                            a.getId(), a.getTitle(),
                            a.getTeacher() != null ? a.getTeacher().getFullName() : null,
                            className,
                            a.getAssignedAt(), a.getDueAt(), subCount, a.getCreatedAt()
                    );
                }).toList();
    }

    @Override
    @Transactional
    public Integer submitAssignment(Integer assignmentId, Integer studentId, Integer parentId,
                                    String textAnswer, List<MultipartFile> files) {
        // WHY validate assignment exists: tránh tạo submission mồ côi (dangling FK
        //      integrity thường được DB enforce nhưng message sẽ khó hiểu cho FE).
        if (!assignmentRepository.existsById(assignmentId)) {
            throw new ResourceNotFoundException("Assignment not found: " + assignmentId);
        }

        AssignmentSubmission submission = AssignmentSubmission.builder()
                .assignmentId(assignmentId)
                .studentId(studentId)
                .parentId(parentId)
                .textAnswer(textAnswer)
                .submittedAt(LocalDateTime.now())
                .build();

        AssignmentSubmission saved = submissionRepository.save(submission);

        // WHY lưu file SAU khi persist submission: cần submissionId làm
        //      attachableId. Nếu rollback vì file system fail, Hibernate sẽ
        //      @Transactional revert record submission đồng thời.
        if (files != null && !files.isEmpty()) {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) continue;

                String fileUrl = fileService.saveFile(file, "submissions");
                Attachment attachment = Attachment.builder()
                        .attachableType(AttachableType.SUBMISSION)
                        .attachableId(saved.getId())
                        .fileUrl(fileUrl)
                        .fileType(file.getContentType())
                        .description(file.getOriginalFilename())
                        .build();
                attachmentRepository.save(attachment);
            }
        }

        return saved.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubmissionSummary> getSubmissionsByAssignments(List<Integer> assignmentIds) {
        if (assignmentIds == null || assignmentIds.isEmpty()) {
            return Collections.emptyList();
        }

        return submissionRepository.findWithDetailsByAssignmentIdIn(assignmentIds).stream()
                .map(s -> {
                    List<AttachmentInfo> subAttachments = attachmentRepository
                            .findByAttachableTypeAndAttachableId(AttachableType.SUBMISSION, s.getId()).stream()
                            .map(this::toAttachmentInfo)
                            .toList();
                    return new SubmissionSummary(
                            s.getId(),
                            s.getStudent() != null ? s.getStudent().getFullName() : null,
                            s.getParent() != null ? s.getParent().getFullName() : null,
                            s.getTextAnswer(), s.getSubmittedAt(), subAttachments
                    );
                }).toList();
    }
}
