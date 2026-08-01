package com.moovpark.moovparkbackend.dto.response.portal;

public record PhysicalContractUploadResponse(
        boolean uploaded,
        String fileName,
        String fileSize,
        String uploadedAt,
        /** Đường dẫn file (raw, chưa qua getFileUrl) — investor tự xem lại bản giấy đã nộp. */
        String fileUrl
) {}
