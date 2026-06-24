package com.moovpark.moovparkbackend.models.enums;

/**
 * WHY: .NET dùng magic strings ("Currently studying", "No longer studying", "Finish").
 * Java dùng constants để type-safe + autocomplete.
 */
public final class StudentStatus {
    public static final String CURRENTLY_STUDYING = "Currently studying";   // Học viên chính thức (đếm quota)
    public static final String TEMPORARILY_SUSPENDED = "Temporarily suspended"; // Bảo lưu / Tạm nghỉ
    public static final String NO_LONGER_STUDYING = "No longer studying";   // Đã nghỉ hẳn
    public static final String FINISH = "Finish";                          // Đã tốt nghiệp

    /** Tập hợp status hợp lệ — dùng validate khi đổi status (chặn chuỗi tùy ý từ client). */
    public static final java.util.Set<String> ALL = java.util.Set.of(
            CURRENTLY_STUDYING, TEMPORARILY_SUSPENDED, NO_LONGER_STUDYING, FINISH);

    public static boolean isValid(String status) {
        return status != null && ALL.contains(status);
    }

    private StudentStatus() {}
}
