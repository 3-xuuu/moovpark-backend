package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Response DTOs cho quản lý Sales hệ thống (SYSTEM_SALES). Mirror SystemAccountantResponses.
 */
public class SystemSalesResponses {

    public record SystemSalesItem(
            Integer id,
            String fullName,
            String email,
            String phone,
            boolean active,
            LocalDateTime createdAt
    ) {}
}
