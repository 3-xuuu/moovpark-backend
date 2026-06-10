package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Response DTOs cho quản lý Kế toán hệ thống (SYSTEM_ACCOUNTANT).
 */
public class SystemAccountantResponses {

    public record SystemAccountantItem(
            Integer id,
            String fullName,
            String email,
            String phone,
            boolean active,
            LocalDateTime createdAt
    ) {}
}
