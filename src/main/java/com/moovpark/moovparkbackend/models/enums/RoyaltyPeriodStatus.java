package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời 1 kỳ đối soát royalty.
 * DRAFT → CLOSED (chốt sổ, bất biến) → COLLECTED (đã thu tiền thật).
 */
public enum RoyaltyPeriodStatus {
    DRAFT,
    CLOSED,
    COLLECTED
}
