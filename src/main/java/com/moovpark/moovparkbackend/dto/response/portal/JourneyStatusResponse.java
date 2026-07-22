package com.moovpark.moovparkbackend.dto.response.portal;

import java.util.List;

public record JourneyStatusResponse(
        int currentStage,
        boolean allDocumentsAccepted,
        JourneyDocumentsResponse documents,
        PhysicalContractUploadResponse physicalContractUpload,
        String auditIp,
        String productLine,
        /** Hành trình cấp cao cho JourneyTracker/sidebar lock — KHÔNG cùng độ chi tiết với currentStage
         *  (currentStage là 1..5 gate nội bộ NDA/contract; steps là 4 hoặc 5 mốc business theo productLine). */
        List<JourneyStepResponse> steps,
        /** ISO datetime MoovPark countersign hợp đồng — null = chưa countersign. */
        String countersignedAt
) {}
