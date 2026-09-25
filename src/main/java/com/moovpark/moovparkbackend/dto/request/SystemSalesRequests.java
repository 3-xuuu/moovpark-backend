package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request DTOs cho quản lý Sales hệ thống (SYSTEM_SALES).
 * Chỉ SYSTEM_ADMIN dùng. Mirror SystemAccountantRequests.
 */
public class SystemSalesRequests {

    public record CreateSystemSales(
            @NotBlank(message = "Full name is required")
            @Size(max = 255)
            String fullName,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email")
            @Size(max = 100)
            String email,

            @Size(max = 15)
            String phone
    ) {}
}
