package com.moovpark.moovparkbackend.models.enums;

/**
 * WHY: .NET dùng magic strings ("Currently studying", "No longer studying", "Finish").
 * Java dùng constants để type-safe + autocomplete.
 */
public final class StudentStatus {
    public static final String CURRENTLY_STUDYING = "Currently studying";
    public static final String NO_LONGER_STUDYING = "No longer studying";
    public static final String FINISH = "Finish";

    private StudentStatus() {}
}
