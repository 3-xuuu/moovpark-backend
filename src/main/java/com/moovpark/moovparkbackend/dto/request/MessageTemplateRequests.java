package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

public class MessageTemplateRequests {

    /** Tạo / sửa kịch bản. Chỉ chủ trường. */
    @Builder
    public record SaveTemplateRequest(
            @NotBlank(message = "Title is required")
            @Size(max = 200, message = "Title must be at most 200 characters")
            String title,

            @NotBlank(message = "Body is required")
            String body,

            @Size(max = 50, message = "Category must be at most 50 characters")
            String category,

            /** Nhỏ hơn = lên trước. Null → giữ nguyên (sửa) hoặc 0 (tạo mới). */
            Integer sortOrder,

            /** Null → giữ nguyên (sửa) hoặc bật (tạo mới). */
            Boolean active
    ) {}
}
