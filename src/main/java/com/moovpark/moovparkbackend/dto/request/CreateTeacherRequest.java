package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Create Teacher account — User + Teacher + Certificates.
 * <p>
 * WHY no password field: backend tự sinh secure temp password để tránh
 * (1) FE hard-code prefix dễ đoán, (2) lộ thuật toán password ra client.
 * Temp password sẽ được gửi qua email kèm yêu cầu đổi ở lần login đầu.
 * Avatar + certificate files handled separately as MultipartFile/MultipartFile[].
 */
public record CreateTeacherRequest(
        @NotBlank String fullName,
        @NotBlank String email,
        @NotBlank String username,
        String degree,
        LocalDate dateOfBirth,
        String gender,
        String phoneNumber,
        String address,
        String areaOfExpertise,
        String yearsOfExperience,
        String portfolioUrl,
        String tellUs
) {}
