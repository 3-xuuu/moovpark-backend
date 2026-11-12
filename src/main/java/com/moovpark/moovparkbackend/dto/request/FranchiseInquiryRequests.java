package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;

public class FranchiseInquiryRequests {

    @Builder
    public record CreateFranchiseInquiryRequest(
            @NotBlank(message = "Name is required")
            @Size(max = 150, message = "Name is too long")
            String name,
            @NotBlank(message = "Phone is required")
            @Size(max = 40, message = "Phone number is too long")
            String phone,
            @Email(message = "Invalid email address")
            @Size(max = 254, message = "Email is too long")
            String email,
            @Size(max = 100, message = "Country is too long")
            String country,
            @Size(max = 100, message = "Province is too long")
            String province,
            @Size(max = 100, message = "Investment capital is too long")
            String investmentCapital,
            @Size(max = 2000, message = "Message is too long")
            String message,
            @Size(max = 100, message = "Source is too long")
            String source,
            /** Token xác minh người thật; không bao giờ lưu hay log. */
            @Size(max = 2048, message = "Verification token is too long")
            String botToken
    ) {}

    public record UpdateFranchiseInquiryStatusRequest(
            @NotBlank(message = "Status is required")
            String status
    ) {}
}
