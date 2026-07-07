package com.moovpark.moovparkbackend.dto.response;

import lombok.Builder;

public class FranchiseInquiryResponses {

    @Builder
    public record FranchiseInquiryResponse(
            Integer id,
            String name,
            String phone,
            String email,
            String country,
            String province,
            String investmentCapital,
            String message,
            String source,
            String status,
            String createdAt
    ) {}
}
