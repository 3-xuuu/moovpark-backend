package com.moovpark.moovparkbackend.dto.response.portal;

public record ProfileStatusResponse(
        String status,
        int currentStage,
        boolean canEdit
) {}
