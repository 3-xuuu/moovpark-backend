package com.moovpark.moovparkbackend.models.enums;

/** Vòng đời lớp phụ huynh đăng công khai (docs/TALENT_PLAN.md Phase 2c). */
public enum TalentClassStatus {
    PENDING_REVIEW, // Bị bộ lọc rủi ro gắn cờ, chờ admin duyệt — chưa hiện công khai
    PUBLISHED,      // Hiện trên /classes, nhận người nhận lớp
    REJECTED,       // Admin từ chối (có lý do)
    FILLED,         // Phụ huynh đã chọn một người — ngừng nhận
    CLOSED,         // Phụ huynh tự đóng
    EXPIRED;        // Quá 30 ngày

    /** Còn nhận người nhận lớp / còn trên bảng tin. */
    public boolean isOpen() {
        return this == PUBLISHED;
    }
}
