package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Public Teacher Application Request (from "Join Our Network" web page).
 */
public record PublicTeacherApplyRequest(
        @NotBlank String fullName,
        @NotBlank @Email String email,
        @NotBlank String phone,
        String preferredContact,
        String areaOfExpertise,
        String yearsOfExperience,
        String tellUs
) {}
