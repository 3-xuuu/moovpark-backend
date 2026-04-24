package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class ConsultationResponses {

    @Builder
    public record ConsultationResponse(
            Integer id,
            String name,
            String phone,
            String email,
            String interests,
            String checkInDate,
            String notes,
            String source,
            String status,
            String createdAt
    ) {}
}
