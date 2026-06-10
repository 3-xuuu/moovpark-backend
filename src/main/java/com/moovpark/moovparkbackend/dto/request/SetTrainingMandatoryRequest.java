package com.moovpark.moovparkbackend.dto.request;

/**
 * Body cho PATCH /api/training-materials/{id}/mandatory.
 * SYSTEM_ADMIN bật/tắt cờ "bắt buộc đọc" của 1 tài liệu đào tạo.
 */
public record SetTrainingMandatoryRequest(boolean mandatory) {}
