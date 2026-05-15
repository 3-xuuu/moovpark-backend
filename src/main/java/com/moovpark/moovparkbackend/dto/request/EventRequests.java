package com.moovpark.moovparkbackend.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class EventRequests {

    // WHY @PositiveOrZero (khong @Positive)?
    //   → price = 0 hop le (event free co chu y). Chi cam am.
    //   → null cung hop le (chua dat gia, vd workshop tu van).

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
            Integer currentBookings,
            @PositiveOrZero BigDecimal price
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
            Integer currentBookings,
            @PositiveOrZero BigDecimal price
    ) {}
}
