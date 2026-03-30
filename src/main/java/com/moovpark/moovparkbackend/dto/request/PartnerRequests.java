package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * DTOs cho Partner/Teacher registration và các thao tác quản lý.
 */
public class PartnerRequests {

    // ── Đăng ký Partner hoặc Teacher (PartnerApiController.RegisterPartner) ──
    public record RegisterRequest(
            @NotBlank(message = "FullName is required")
            String fullName,

            String username,

            @NotBlank @Email(message = "Valid email is required")
            String email,

            String phone,

            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters")
            String password,

            @NotBlank(message = "userType must be 'partner' or 'teacher'")
            @Pattern(regexp = "^(partner|teacher)$", message = "userType must be 'partner' or 'teacher'")
            String userType,

            String planName,

            // Teacher-specific fields
            String preferredContact,
            String areaOfExpertise,
            String yearsOfExperience,
            String portfolioUrl,
            String tellUs
    ) {}

    // ── Gộp file upload vào DTO wrapper vì MultipartFile không dùng trong record ──
    public record RegisterWithFileRequest(
            RegisterRequest data,
            MultipartFile cvFile       // nullable — chỉ dùng cho Teacher
    ) {}

    // ── Thêm partner con dưới Center ──
    public record AddPartnerRequest(
            @NotBlank @Email String email,
            @NotBlank String centerName,
            @NotBlank String phone,
            String planName
    ) {}

    // ── Cập nhật trạng thái Partner ──
    public record UpdateStatusRequest(
            @NotBlank String status
    ) {}
}
