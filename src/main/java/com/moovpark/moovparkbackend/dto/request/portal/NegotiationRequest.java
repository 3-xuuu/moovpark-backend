package com.moovpark.moovparkbackend.dto.request.portal;

public record NegotiationRequest(
        String category,
        String title,
        String details,
        String justification,
        String priority
) {}
