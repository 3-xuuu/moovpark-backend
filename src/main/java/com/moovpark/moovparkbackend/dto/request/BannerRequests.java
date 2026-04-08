package com.moovpark.moovparkbackend.dto.request;

/**
 * Request DTOs cho Banner module.
 */
public class BannerRequests {

    public record SaveBannerRequest(
            String link
    ) {}
}
