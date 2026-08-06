package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Payload tạo/sửa chương. {@code courseId} chỉ bắt buộc khi tạo. */
public record AcademyModuleRequest(
        Integer courseId,
        @NotBlank String title,
        Integer sortOrder
) {
}
