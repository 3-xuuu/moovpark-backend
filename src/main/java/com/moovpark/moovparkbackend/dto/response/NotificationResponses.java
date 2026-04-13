package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Notification module.
 */
public class NotificationResponses {

    public record NotificationSummary(
            Integer id,
            String title,
            String message,
            String url,
            String type,
            Integer courseId,
            String courseName,
            Integer classId,
            String className,
            LocalDateTime createdAt
    ) {}

    public record SendResult(boolean success, String url) {}
}
