package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import jakarta.validation.constraints.NotNull;

/** Request để tạo/save RegistrationRequest. */
public record RegistrationRequest(
        @NotNull Integer studentId,
        @NotNull Integer classId,
        Integer parentId,
        RegistrationStatus status,
        String note
) {}
