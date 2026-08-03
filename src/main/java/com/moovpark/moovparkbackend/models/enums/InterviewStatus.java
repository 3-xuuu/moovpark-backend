package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời 1 buổi phỏng vấn.
 * SCHEDULED (đã hẹn) → LIVE (phòng đã mở) → COMPLETED, hoặc CANCELLED bất kỳ lúc nào.
 */
public enum InterviewStatus {
    SCHEDULED,
    LIVE,
    COMPLETED,
    CANCELLED
}
