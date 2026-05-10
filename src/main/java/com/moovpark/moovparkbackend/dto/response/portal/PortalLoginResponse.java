package com.moovpark.moovparkbackend.dto.response.portal;

public record PortalLoginResponse(
        boolean success,
        String message,
        String token,
        String refreshToken,
        InvestorProfileResponse data
) {}
