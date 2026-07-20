package com.moovpark.moovparkbackend.dto.request.portal;

public record UpdateProfileRequest(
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
        String premisesStatus,
        String businessLicenseNo,
        String bankAccountInfo,
        Integer activeBranchCount,
        String trainingPrograms,
        String expansionRoadmap
) {}
