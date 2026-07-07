package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;

public class FranchiseInquiryRequests {

    @Builder
    public record CreateFranchiseInquiryRequest(
            @NotBlank(message = "Name is required")
            String name,
            @NotBlank(message = "Phone is required")
            String phone,
            String email,
            String country,
            String province,
            String investmentCapital,
            String message,
            String source
    ) {}

    public record UpdateFranchiseInquiryStatusRequest(
            @NotBlank(message = "Status is required")
            String status
    ) {}
}
