package com.moovpark.moovparkbackend.models.enums;

import java.util.List;

public enum RegistrationStatus {
    PENDING,    // Chờ duyệt
    PAID,       // Đã duyệt, chờ đóng tiền (đang giữ chỗ)
    CONFIRMED,  // Đã vào lớp
    CANCELLED,  // Bị từ chối / huỷ
    EXPIRED,    // Đã duyệt nhưng quá hạn giữ chỗ mà không trả tiền (hoặc không nhận lời mời chỗ kịp)
    WAITLISTED; // Lớp đầy: đang chờ chỗ (có lời mời nếu waitlistOfferExpiresAt còn hạn)

    /**
     * Đơn đã kết thúc mà không có chỗ: không chặn đăng ký lại cùng lớp, không tính sĩ số. Dùng cho kiểm trùng thay vì
     * so với riêng CANCELLED — EXPIRED cũng phải đăng ký lại được.
     */
    public static final List<RegistrationStatus> WITHOUT_SEAT = List.of(CANCELLED, EXPIRED);
}
