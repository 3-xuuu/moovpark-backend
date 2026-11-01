package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời của một người liên hệ từ marketing sang sales. Khác {@link CrmStage} (giai đoạn của MỘT deal): lifecycle là
 * trạng thái của người, đi một chiều lên LEAD → MQL → SQL → CUSTOMER.
 *
 * <p>Tự động chỉ được đi LÊN ({@link #rank}); hạ cấp và {@link #DISQUALIFIED} do người đặt, vì máy không biết một khách
 * không phù hợp. Lưu theo tên, nên thêm giá trị mới không đổi dữ liệu cũ.</p>
 */
public enum CrmLifecycle {
    LEAD(0),          // Mới vào
    MQL(1),           // Marketing coi là đủ nóng: đánh dấu tay hoặc điểm >= ngưỡng
    SQL(2),           // Sales đã nhận hoặc đã tạo deal
    CUSTOMER(3),      // Đã chốt (deal WON) hoặc đã là trung tâm dùng nền tảng
    DISQUALIFIED(-1); // Không phù hợp; không tự động nâng lên nữa

    private final int rank;

    CrmLifecycle(int rank) {
        this.rank = rank;
    }

    public int rank() {
        return rank;
    }

    /** Các mức mà việc tự động được phép nâng lên {@code target} (thấp hơn target, không kể DISQUALIFIED). */
    public static java.util.List<CrmLifecycle> below(CrmLifecycle target) {
        return java.util.Arrays.stream(values()).filter(l -> l.rank >= 0 && l.rank < target.rank).toList();
    }
}
