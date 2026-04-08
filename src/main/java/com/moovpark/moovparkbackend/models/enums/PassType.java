package com.moovpark.moovparkbackend.models.enums;

/**
 * WHY: .NET dùng magic int (1=Daily/DurationDays, 2=Session/RemainingSessions).
 */
public enum PassType {
    DAILY(1),
    SESSION(2);

    private final int code;

    PassType(int code) { this.code = code; }

    public int getCode() { return code; }

    public static PassType fromCode(int code) {
        return switch (code) {
            case 1 -> DAILY;
            case 2 -> SESSION;
            default -> throw new IllegalArgumentException("Unknown PassType code: " + code);
        };
    }
}
