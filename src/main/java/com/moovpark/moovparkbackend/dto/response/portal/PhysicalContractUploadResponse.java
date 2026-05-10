package com.moovpark.moovparkbackend.dto.response.portal;

public record PhysicalContractUploadResponse(
        boolean uploaded,
        String fileName,
        String fileSize,
        String uploadedAt
) {}
