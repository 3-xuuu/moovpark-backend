package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời nội bộ của một churn-risk snapshot. */
public enum ChurnRiskHandlingStatus {
    GENERATING,
    OPEN,
    CONTACTED,
    RESOLVED,
    DISMISSED
}
