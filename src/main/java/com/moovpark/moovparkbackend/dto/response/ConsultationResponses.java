package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class ConsultationResponses {

    @Builder
    public record ConsultationResponse(
            Integer id,
            String name,
            String phone,
            String interests,
            String checkInDate,
            String notes,
            String status,
            String createdAt
    ) {}
}
