package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho Message module.
 */
public class MessageRequests {

    public record SendMessageRequest(
            @NotNull(message = "Receiver ID is required")
            Integer receiverId,
            @NotBlank(message = "Message text is required")
            String messageText
    ) {}
}
