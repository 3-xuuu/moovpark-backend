package com.moovpark.moovparkbackend.models.enums;

/**
 * Giai đoạn bán hàng của Moov với một trung tâm (khác {@link LeadStage} là phễu tuyển sinh phụ huynh).
 * NEW → CONTACTED → DEMO → PROPOSAL → WON, hoặc rẽ LOST bất kỳ lúc nào.
 */
public enum CrmStage {
    NEW,        // Mới vào, chưa ai liên hệ
    CONTACTED,  // Đã gọi/nhắn/gửi thư lần đầu
    DEMO,       // Đã hẹn hoặc đã demo
    PROPOSAL,   // Đã gửi báo giá
    WON,        // Chốt
    LOST;       // Mất — bắt buộc có lý do

    public boolean isClosed() {
        return this == WON || this == LOST;
    }
}
