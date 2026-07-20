package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho Message module.
 */
public class MessageRequests {

    public record SendMessageRequest(
            @NotNull(message = "Receiver ID is required")
            Integer receiverId,
            // Text KHÔNG còn bắt buộc: một tin có thể chỉ mang đính kèm (gửi mỗi ảnh).
            // Ràng buộc "phải có text HOẶC đính kèm" nằm ở validAttachmentOrText().
            String messageText,
            String attachmentUrl,
            String attachmentType,
            String attachmentName,
            Long attachmentSizeBytes
    ) {
        /** Tin rỗng hoàn toàn (không text, không tệp) là vô nghĩa — chặn từ lớp DTO. */
        @AssertTrue(message = "A message needs text or an attachment")
        public boolean isValidAttachmentOrText() {
            return (messageText != null && !messageText.isBlank())
                    || (attachmentUrl != null && !attachmentUrl.isBlank());
        }
    }
}
