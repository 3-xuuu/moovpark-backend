package com.moovpark.moovparkbackend.dto.request.admin;

import jakarta.validation.constraints.NotBlank;

public record InitializeCenterRequest(
        /** ISO 3166-1 alpha-2, vd "VN", "SG" — Investment không tự có country, admin chọn tay lúc khởi tạo. */
        @NotBlank String country
) {}
