package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Assignment module.
 */
public class AssignmentResponses {

    public record AssignmentSummary(
            Integer id,
            String title,
            Integer classScheduleId,
            Integer teacherId,
            String teacherName,
            String className,
            LocalDateTime assignedAt,
            LocalDateTime dueAt,
            int submissionCount,
            List<AssignmentAttachmentInfo> attachments,
            LocalDateTime createdAt
    ) {}

    public record AssignmentDetail(
            Integer id,
            String title,
            String description,
            Integer classScheduleId,
            Integer teacherId,
            String teacherName,
            String className,
            LocalDateTime assignedAt,
            LocalDateTime dueAt,
            List<AssignmentAttachmentInfo> attachments,
            List<SubmissionSummary> submissions,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record SubmissionSummary(
            Integer id,
            Integer assignmentId,
            Integer studentId,
            String studentName,
            String parentName,
            String textAnswer,
            LocalDateTime submittedAt,
            List<SubmissionAttachmentInfo> attachments
    ) {}

    public record AssignmentAttachmentInfo(
            Integer id,
            Integer assignmentId,
            String fileUrl,
            String fileType,
            String description
    ) {}

    public record SubmissionAttachmentInfo(
            Integer id,
            Integer assignmentSubmissionId,
            String fileUrl,
            String fileType,
            String description
    ) {}
}
