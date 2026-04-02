package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * DTOs cho các yêu cầu liên quan đến Partner và registration.
 */
public class PartnerRequests {

    /**
     * DTO đăng ký tài khoản Partner / Teacher cơ bản.
     */
    public record RegisterRequest(
            @NotBlank(message = "FullName is required")
            String fullName,

            String username,

            @NotBlank @Email(message = "Valid email is required")
            String email,

            String phone,

            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters")
            String password,

            @NotBlank(message = "userType must be 'partner', 'teacher' or 'center'")
            String userType,

            String planName,

            // Teacher secondary info
            String preferredContact,
            String areaOfExpertise,
            String yearsOfExperience,
            String portfolioUrl,
            String tellUs
    ) {}

    /**
     * Wrapper bao gồm cả file đính kèm cho Teacher.
     */
    public record RegisterWithFileRequest(
            RegisterRequest data,
            MultipartFile cvFile
    ) {}

    /**
     * CENTER thêm Partner con (Sub-partner).
     * WHY: Đổi centerName -> name để đồng bộ với định nghĩa Partner Aggregate Root.
     */
    public record AddPartnerRequest(
            @NotBlank @Email String email,
            @NotBlank String name,
            @NotBlank String phone,
            String planName
    ) {}

    public record UpdateStatusRequest(
            @NotBlank String status
    ) {}
}
