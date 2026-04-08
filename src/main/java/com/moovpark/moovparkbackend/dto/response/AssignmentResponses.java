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
            String teacherName,
            String className,
            LocalDateTime assignedAt,
            LocalDateTime dueAt,
            int submissionCount,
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
            List<AttachmentInfo> attachments,
            List<SubmissionSummary> submissions,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record SubmissionSummary(
            Integer id,
            String studentName,
            String parentName,
            String textAnswer,
            LocalDateTime submittedAt,
            List<AttachmentInfo> attachments
    ) {}

    public record AttachmentInfo(
            Integer id,
            String fileUrl,
            String fileType,
            String description
    ) {}
}
