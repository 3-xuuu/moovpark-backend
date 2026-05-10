package com.moovpark.moovparkbackend.dto.response.portal;

public record PartnerRegistrationResponse(
        boolean success,
        String message,
        Integer registrationId
) {}
