package com.moovpark.moovparkbackend.dto.request.portal;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PartnerRegistrationRequest(
        @NotBlank(message = "Full name is required")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Phone is required")
        String phone,

        String message,

        /** MOOVPARK_LICENSING | MOOVOS_FRANCHISE — null/blank → mặc định Licensing (controller xử lý). */
        String productLine,

        /** HAS_SITE | SEEKING_SITE — chỉ nhánh Licensing gửi. */
        String premisesStatus
) {}
