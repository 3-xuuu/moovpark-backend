package com.moovpark.moovparkbackend.models.enums;

/**
 * GuestOrderStatus — Trạng thái đơn hàng khách vãng lai.
 *
 * PENDING   → Khách vừa đặt, chưa thanh toán.
 * PAID      → Khách đã chuyển khoản (chờ Admin xác nhận).
 * CONFIRMED → Admin xác nhận, MoovPass đã sinh + gửi QR về email.
 * CANCELLED → Admin từ chối hoặc khách huỷ.
 * EXPIRED   → Quá thời hạn thanh toán (auto / manual).
 */
public enum GuestOrderStatus {
    PENDING,
    PAID,
    CONFIRMED,
    CANCELLED,
    EXPIRED
}
