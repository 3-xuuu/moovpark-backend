package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

public record TrainingMaterialResponse(
        Integer id,
        String name,
        String type,
        Long size,
        String url,
        String category,
        String language,
        boolean mandatory,
        LocalDateTime createdAt
) {}
