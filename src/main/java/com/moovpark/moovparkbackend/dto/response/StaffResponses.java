package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.StaffRole;

import java.time.LocalDateTime;

/**
 * Response DTOs cho Staff module.
 */
public class StaffResponses {

    public record StaffSummary(
            Integer id,
            Integer userId,
            String fullName,
            String email,
            String phone,
            StaffRole role,
            String position,
            boolean active,
            LocalDateTime createdAt
    ) {}
}
