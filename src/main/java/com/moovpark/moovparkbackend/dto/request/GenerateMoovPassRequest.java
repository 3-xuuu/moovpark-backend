package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request tạo MoovPass keys.
 * <p>
 * passCategory: 1 = Entry Pass (batch, numberOfKeys), 2 = Class Pass (single, classId required).
 * userId: "stu-123" hoặc "par-456" — parsed tại service.
 */
public record GenerateMoovPassRequest(
        String userId,
        Integer classId,

        @NotNull(message = "Quantity is required.")
        @Min(value = 1, message = "Quantity must be at least 1.")
        @Max(value = 1000, message = "Quantity must be at most 1000.")
        int quantity,

        @NotNull(message = "Pass category is required.")
        int passCategory,

        @Min(value = 1, message = "Number of keys must be at least 1.")
        @Max(value = 100, message = "Number of keys must be at most 100.")
        int numberOfKeys,

        /** Tên trẻ free-text — Entry/Day Pass bán tại quầy (không bắt buộc khi đã chọn userId). */
        String childName,

        /** Tên phụ huynh free-text — optional. */
        String parentName
) {
    public GenerateMoovPassRequest {
        if (numberOfKeys <= 0) numberOfKeys = 1;
    }
}
