package com.moovpark.moovparkbackend.dto.response.portal;

public record DocumentStatusResponse(
        boolean isViewed,
        boolean isAccepted,
        String viewedAt,
        String acceptedAt
) {}
