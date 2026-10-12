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
    /**
     * Đã chốt từ lead nhưng CHƯA có ghi danh (chưa trả tiền vào lớp). Không tính quota gói và không vào danh sách
     * rủi ro rời bỏ; thành {@link #CURRENTLY_STUDYING} khi thu đủ tiền (EnrollmentService.enroll). Trước đây chốt lead
     * tạo học viên "đang học" ngay → ăn quota dù chưa trả đồng nào, và không trả tiền vẫn tính là đang học.
     */
    public static final String PENDING_ENROLLMENT = "Pending enrollment";

    /** Tập hợp status hợp lệ — dùng validate khi đổi status (chặn chuỗi tùy ý từ client). */
    public static final java.util.Set<String> ALL = java.util.Set.of(
            CURRENTLY_STUDYING, TEMPORARILY_SUSPENDED, NO_LONGER_STUDYING, FINISH, PENDING_ENROLLMENT);

    public static boolean isValid(String status) {
        return status != null && ALL.contains(status);
    }

    private StudentStatus() {}
}
