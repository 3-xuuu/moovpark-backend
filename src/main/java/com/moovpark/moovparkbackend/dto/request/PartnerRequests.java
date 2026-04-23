package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Request DTOs cho Partner module.
 * Mỗi record tương ứng 1 use-case cụ thể.
 */
public class PartnerRequests {

    /** Đăng ký tài khoản Partner / Teacher / Center. */
    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            String fullName,

            String username,

            @NotBlank @Email(message = "Valid email is required")
            String email,

            String phone,

            @NotBlank @Size(min = 8, message = "Password must be at least 8 characters")
            String password,

            @NotBlank(message = "User type must be 'partner', 'teacher', or 'center'")
            String userType,

            String planName,

            // Teacher-specific fields
            String preferredContact,
            String areaOfExpertise,
            String yearsOfExperience,
            String portfolioUrl,
            String tellUs,

            String complexModel
    ) {}

    /** Wrapper kèm file CV cho Teacher registration. */
    public record RegisterWithFileRequest(
            RegisterRequest data,
            MultipartFile cvFile
    ) {}

    /** CENTER thêm sub-partner. */
    public record AddPartnerRequest(
            @NotBlank @Email String email,
            @NotBlank String name,
            @NotBlank String phone,
            String planName
    ) {}

    /** Cập nhật status Partner. */
    public record UpdateStatusRequest(
            @NotBlank String status
    ) {}

    /** Cập nhật thông tin profile Partner. */
    public record UpdateProfileRequest(
            String name,
            String address,
            String phone,
            String introduction,
            String avatarUrl,
            String coverUrl,
            String image,
            String country,
            // Branding fields
            String slogan,
            String primaryColor,
            String facebookUrl,
            String instagramUrl,
            String youtubeUrl,
            String fontFamily,
            String borderRadius,
            String headerColor,
            String footerColor,
            String sectionColor,
            /**
             * Mô hình Complex — chỉ áp dụng khi type=COMPLEX.
             * Giá trị: "STANDARD" | "FLAGSHIP" | "RESORT".
             * Null → giữ nguyên (không ghi đè).
             */
            String complexModel
    ) {}
}
