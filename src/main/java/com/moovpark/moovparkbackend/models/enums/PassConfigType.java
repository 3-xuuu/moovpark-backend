package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại MoovPass key — dùng trong PassConfig JSONB.
 * WHY: .NET dùng magic number (1, 2, 3) → chuyển sang enum cho type-safe.
 */
public enum PassConfigType {
    ENTRY,
    DAY,
    SESSION
}
