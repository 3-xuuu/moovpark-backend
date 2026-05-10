package com.moovpark.moovparkbackend.dto.response.portal;

public record JourneyStatusResponse(
        int currentStage,
        boolean allDocumentsAccepted,
        JourneyDocumentsResponse documents,
        PhysicalContractUploadResponse physicalContractUpload,
        String auditIp
) {}
