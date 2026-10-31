package com.moovpark.moovparkbackend.models.enums;

/**
 * Giai đoạn bán hàng của Moov với một trung tâm (khác {@link LeadStage} là phễu tuyển sinh phụ huynh).
 * NEW → CONTACTED → DEMO → PROPOSAL → WON, hoặc rẽ LOST bất kỳ lúc nào.
 *
 * <p>{@code probability} (phần trăm cơ hội chốt) và {@code rottingDays} (ở giai đoạn này quá chừng ấy ngày thì thẻ bị
 * coi là "nguội") là mặc định của phễu, trả cho web qua {@code GET /config} để màn hình và báo cáo dùng cùng một số.
 * Giai đoạn đã đóng (WON, LOST) không có "nguội". Lưu theo tên, nên thêm trường vào enum không đổi dữ liệu.</p>
 */
public enum CrmStage {
    NEW(10, 3),         // Mới vào, chưa ai liên hệ
    CONTACTED(25, 7),   // Đã gọi/nhắn/gửi thư lần đầu
    DEMO(50, 10),       // Đã hẹn hoặc đã demo
    PROPOSAL(75, 14),   // Đã gửi báo giá
    WON(100, null),     // Chốt
    LOST(0, null);      // Mất — bắt buộc có lý do

    private final int probability;
    private final Integer rottingDays;

    CrmStage(int probability, Integer rottingDays) {
        this.probability = probability;
        this.rottingDays = rottingDays;
    }

    public int probability() {
        return probability;
    }

    /** null với giai đoạn đã đóng. */
    public Integer rottingDays() {
        return rottingDays;
    }

    public boolean isClosed() {
        return this == WON || this == LOST;
    }
}
