package com.moovpark.moovparkbackend.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

public class EventRequests {

    public record CreateEventRequest(
            @NotBlank String title,
            String description,
            String coverImage,
            String tag,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String location,
            String ctaText,
            String ctaPhone,
            @JsonProperty("isActive") Boolean isActive,
            Integer capacity,
            Integer currentBookings
    ) {}

    public record UpdateEventRequest(
            String title,
            String description,
            String coverImage,
            String tag,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String location,
            String ctaText,
            String ctaPhone,
            @JsonProperty("isActive") Boolean isActive,
            Integer capacity,
            Integer currentBookings
    ) {}
}
