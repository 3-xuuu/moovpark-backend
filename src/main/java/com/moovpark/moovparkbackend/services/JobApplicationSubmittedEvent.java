package com.moovpark.moovparkbackend.services;

/**
 * Domain event — phát ra khi 1 ứng viên nộp hồ sơ (JobApplicationServiceImpl.apply()).
 * Dùng để báo center chủ tin qua email, tách khỏi luồng apply() chính (AFTER_COMMIT).
 */
public record JobApplicationSubmittedEvent(Integer applicationId) {}
