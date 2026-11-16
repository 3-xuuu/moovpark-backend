package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request DTOs (Java 21 Records) — thay thế hoàn toàn các DTO class C#.
 *
 * WHY record: Java 21 record tự sinh constructor, equals, hashCode, toString.
 * WHY @NotBlank: tương đương [Required] annotation của C# DataAnnotations.
 */
public class AuthRequests {

    // ── Login cho Teacher/Parent app mobile (KidsmoovController.Login) ──
    public record AppLoginRequest(
            @NotBlank(message = "Username is required")
            String username,

            @NotBlank(message = "Password is required")
            String password,

            @NotBlank(message = "ClientType is required (Teacher, Parent, or Staff)")
            @Pattern(regexp = "(?i)^(Teacher|Parent|Staff)$", message = "ClientType must be Teacher, Parent, or Staff")
            String clientType      // "Teacher" | "Parent" | "Staff" (MoovPass mobile)
    ) {}

    // ── Login cho Staff/MoovPass web (AuthController.Login) ──
    public record WebLoginRequest(
            @NotBlank(message = "Username is required")
            String username,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    // ── Reset password (KidsmoovController.ResetPassword / AuthController.ResetPassword) ──
    public record ResetPasswordRequest(
            @NotBlank @Email(message = "Valid email is required")
            String email,

            String role    // "Teacher" | "Parent" | "Staff" — optional
    ) {}

    /** TC-C-06: bước 2 của đặt lại mật khẩu app — token từ link email + mật khẩu người dùng tự chọn. */
    public record ConfirmResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 128, message = "New password must be at least 8 characters")
            String newPassword
    ) {}

    // ── Change password (KidsmoovController.ChangePassword) ──
    public record ChangePasswordRequest(
            @NotBlank String username,
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, message = "New password must be at least 8 characters")
            String newPassword
    ) {}

    // ── MoovPass Check-in (AuthController.CheckInMoovPass) ──
    public record CheckInRequest(
            @NotBlank(message = "KeyCode is required")
            String keyCode,

            Integer staffId,    // staff performing scan
            Integer classId     // only for ClassPass (PassType == 2)
    ) {}
}
