package com.moovpark.moovparkbackend.models.enums;

/**
 * WHY: .NET dùng magic int (1=Entry, 2=Class). Java dùng enum cho type-safe.
 * Giữ DB value = int (ORDINAL+1) để backward-compatible.
 */
public enum PassCategory {
    ENTRY_PASS(1),
    CLASS_PASS(2);

    private final int code;

    PassCategory(int code) { this.code = code; }

    public int getCode() { return code; }

    public static PassCategory fromCode(int code) {
        return switch (code) {
            case 1 -> ENTRY_PASS;
            case 2 -> CLASS_PASS;
            default -> throw new IllegalArgumentException("Unknown PassCategory code: " + code);
        };
    }
}
