package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/** Update student + parent info together — no class changes here (use BulkAssign/Withdraw). */
public record StudentUpdateRequest(
        @NotNull Integer id,
        @NotBlank String fullName,
        String gender,
        LocalDate dateOfBirth,
        String status,

        @NotNull Integer parentId,
        String parentFullName,
        String parentPhone,
        String parentEmail,
        String parentAddress,

        List<StudentResponse.DescriptionItem> descriptions
) {}
