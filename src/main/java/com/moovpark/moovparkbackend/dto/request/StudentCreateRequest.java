package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.List;

/**
 * CreateStudent request — dual-mode:
 * - parentId != null → link to existing parent
 * - parentId == null → create new parent (userName + password required)
 */
public record StudentCreateRequest(
        @NotBlank String fullName,
        String gender,
        LocalDate dateOfBirth,
        String status,

        // Existing parent mode
        Integer parentId,

        // New parent mode
        String parentFullName,
        String parentPhone,
        String parentEmail,
        String parentAddress,
        String userName,
        String password,

        List<StudentResponse.DescriptionItem> descriptions
) {}
