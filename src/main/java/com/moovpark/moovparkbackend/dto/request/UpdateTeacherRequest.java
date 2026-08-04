package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Update Teacher profile — mutable fields only.
 * WHY không có username: username là credential, không cho phép đổi sau khi tạo.
 * Avatar + certificate files handled separately as MultipartFile/MultipartFile[].
 */
public record UpdateTeacherRequest(
        @NotBlank String fullName,
        @NotBlank String email,
        String degree,
        LocalDate dateOfBirth,
        String gender,
        String phoneNumber,
        String address,
        String areaOfExpertise,
        String yearsOfExperience,
        String portfolioUrl,
        String tellUs,
        Integer jobCategoryId
) {}
