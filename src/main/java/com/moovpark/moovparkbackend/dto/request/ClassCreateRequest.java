package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Request để tạo/sửa lớp học. */
public record ClassCreateRequest(
        @NotBlank String className,
        String note,
        Integer capacity,
        Integer teacherId
) {}
