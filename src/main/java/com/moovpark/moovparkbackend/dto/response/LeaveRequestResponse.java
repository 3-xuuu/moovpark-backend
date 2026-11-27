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
            String studentName,
            /** Thông tin buổi bị xin nghỉ — chỉ điền ở danh sách chờ duyệt của nhân viên (null ở các luồng khác). */
            String className,
            java.time.LocalDate sessionDate,
            java.time.LocalTime sessionStartTime,
            java.time.LocalTime sessionEndTime
    ) {
        /** Bản sao kèm thông tin buổi học; gọi trong transaction vì đọc quan hệ lazy của buổi. */
        public LeaveRequestDto withSession(String className, java.time.LocalDate date,
                                           java.time.LocalTime start, java.time.LocalTime end) {
            return new LeaveRequestDto(id, classScheduleId, studentId, parentId, reasonType, customReason, rejectionReason,
                    attachmentUrl, createdAt, status, approvedByTeacherId, approvedAt, studentName,
                    className, date, start, end);
        }
    }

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
                studentName,
                null, null, null, null
        );
    }
}
