package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Request DTOs cho lịch họp lớp (ClassMeeting).
 */
public class ClassMeetingRequests {

    /** Tạo lịch họp. classId + partnerId lấy từ path/query, không nằm trong body. */
    public record CreateMeetingRequest(
            @NotBlank(message = "Title is required")
            String title,
            String description,
            String location,
            @NotNull(message = "meetingAt is required")
            LocalDateTime meetingAt
    ) {}
}
