package com.moovpark.moovparkbackend.dto.response.portal;

public record JourneyDocumentsResponse(
        DocumentStatusResponse nda,
        DocumentStatusResponse terms,
        DocumentStatusResponse contract
) {}
