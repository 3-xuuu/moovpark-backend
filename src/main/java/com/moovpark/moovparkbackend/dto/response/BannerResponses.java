package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Response DTOs cho Banner module.
 */
public class BannerResponses {

    public record BannerResponse(
            Integer id,
            Integer partnerId,
            String image,
            String link,
            boolean active,
            LocalDateTime createdAt
    ) {}
}
