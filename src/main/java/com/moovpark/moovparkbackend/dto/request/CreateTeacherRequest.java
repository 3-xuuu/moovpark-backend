package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * Create Teacher account — User + Teacher + Certificates.
 * Certificate files handled separately as MultipartFile[].
 */
public record CreateTeacherRequest(
        @NotBlank String fullName,
        @NotBlank String email,
        @NotBlank String username,
        @NotBlank String password,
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
