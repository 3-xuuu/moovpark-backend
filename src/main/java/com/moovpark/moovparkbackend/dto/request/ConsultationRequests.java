package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

public class ConsultationRequests {
    
    @Builder
    public record CreateConsultationRequest(
            @NotBlank(message = "Name is required")
            String name,
            @NotBlank(message = "Phone is required")
            String phone,
            String checkInDate,
            String interests,
            String notes
    ) {}

    public record UpdateConsultationStatusRequest(
            @NotBlank(message = "Status is required")
            String status
    ) {}
}
