package com.moovpark.moovparkbackend.dto.response.portal;

public record InvestorProfileFullResponse(
        Integer id,
        String email,
        String fullName,
        String phone,
        String proposedLocation,
        String legalEntityName,
        String taxCode,
        String legalRepresentative,
        String availableCapital,
        String capitalSource,
        String bankConfirmationFiles,
        String floorArea,
        String address,
        String premisesImages,
        String desiredAreas,
        String specialRequirements,
        String status,
        int currentStage,
        boolean canEdit,
        String productLine,
        String premisesStatus
) {}
