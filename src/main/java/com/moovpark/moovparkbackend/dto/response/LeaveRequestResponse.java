package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.LeaveRequest;
import java.time.LocalDateTime;
import com.moovpark.moovparkbackend.services.storage.SignedFileUrl;

/**
 * Response DTOs cho LeaveRequest module. Entity NEVER leaks ra controller.
 */
public class LeaveRequestResponse {

    public record LeaveRequestDto(
            Integer id,
            Integer classScheduleId,
            Integer studentId,
            Integer parentId,
            String reasonType,
            String customReason,
            String rejectionReason,
            @SignedFileUrl String attachmentUrl,
            LocalDateTime createdAt,
            String status,
            Integer approvedByTeacherId,
            LocalDateTime approvedAt,
            String studentName
    ) {}

    public static LeaveRequestDto fromEntity(LeaveRequest lr) {
        if (lr == null) return null;
        String studentName = lr.getStudent() != null ? lr.getStudent().getFullName() : null;
        return new LeaveRequestDto(
                lr.getId(),
                lr.getClassScheduleId(),
                lr.getStudentId(),
                lr.getParentId(),
                lr.getReasonType() != null ? lr.getReasonType().name() : null,
                lr.getCustomReason(),
                lr.getRejectionReason(),
                lr.getAttachmentUrl(),
                lr.getCreatedAt(),
                lr.getStatus() != null ? lr.getStatus().name() : null,
                lr.getApprovedByTeacherId(),
                lr.getRespondedAt(),
                studentName
        );
    }
}
