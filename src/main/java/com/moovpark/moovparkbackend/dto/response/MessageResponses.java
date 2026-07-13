package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Response DTOs cho Message module.
 */
public class MessageResponses {

    public record MessageSummary(
            Integer id,
            Integer senderId,
            String senderName,
            Integer receiverId,
            String receiverName,
            String messageText,
            LocalDateTime sentAt,
            Boolean isRead,
            String attachmentUrl,
            String attachmentType,
            String attachmentName
    ) {}

    public record UnreadCount(long count) {}
}
