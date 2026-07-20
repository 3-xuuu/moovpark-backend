package com.moovpark.moovparkbackend.dto.response.portal;

public record InvestorProfileResponse(
        Integer id,
        String email,
        String fullName,
        String phone,
        String status,
        Integer currentStage,
        String avatarUrl,
        String capitalRange,
        String productLine
) {}
