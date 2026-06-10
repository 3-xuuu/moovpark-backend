package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTOs cho quản lý Kế toán hệ thống (SYSTEM_ACCOUNTANT).
 * Chỉ SYSTEM_ADMIN dùng.
 */
public class SystemAccountantRequests {

    public record CreateSystemAccountant(
            @NotBlank(message = "Họ tên là bắt buộc")
            @Size(max = 255)
            String fullName,

            @NotBlank(message = "Email là bắt buộc")
            @Email(message = "Email không hợp lệ")
            @Size(max = 100)
            String email,

            @Size(max = 15)
            String phone
    ) {}
}
