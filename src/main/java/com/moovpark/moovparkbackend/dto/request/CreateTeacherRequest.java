package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Create Teacher account — User + Teacher + Certificates.
 * <p>
 * WHY no username field: email IS the username. Simpler mental model for admin
 * and consistent with how most modern platforms handle accounts.
 * <p>
 * WHY no password field: backend tự sinh secure temp password để tránh
 * (1) FE hard-code prefix dễ đoán, (2) lộ thuật toán password ra client.
 * Temp password sẽ được gửi qua email kèm yêu cầu đổi ở lần login đầu.
 * Avatar + certificate files handled separately as MultipartFile/MultipartFile[].
 */
public record CreateTeacherRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        String degree,
        LocalDate dateOfBirth,
        String gender,
        String phoneNumber,
        String address,
        String areaOfExpertise,
        String yearsOfExperience,
        String portfolioUrl,
        String tellUs,
        /** Chức danh (job_categories) — null = chưa gán, admin gán sau qua Sửa. */
        Integer jobCategoryId
) {}
