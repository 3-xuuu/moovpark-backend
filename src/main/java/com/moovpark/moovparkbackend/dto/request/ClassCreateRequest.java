package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

/** Request để tạo/sửa lớp học. */
public record ClassCreateRequest(
        @NotBlank String className,
        String note,
        Integer capacity,
        /** Số buổi của lớp — dùng cấp MoovPass. Optional; nếu có phải > 0. */
        @Positive Integer numberOfSessions,
        Integer teacherId
) {}
