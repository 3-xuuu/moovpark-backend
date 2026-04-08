package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho Staff module (gộp Reception, Academic, Sales, Gate Scanner).
 */
public class StaffRequests {

    public record CreateStaffRequest(
            @NotBlank(message = "Full name is required")
            String fullName,
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,
            String phone,
            String position,
            @NotNull(message = "Staff role is required")
            StaffRole role
    ) {}

    public record UpdateStaffRequest(
            String fullName,
            String email,
            String phone,
            String position,
            StaffRole role,
            Boolean isActive
    ) {}
}
