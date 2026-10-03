package com.moovpark.moovparkbackend.models.enums;

/**
 * {@code PENDING}: đã tạo, chờ tiền. {@code PAID}: tiền đã vào, điểm đã cộng, có hoá đơn.
 * {@code CANCELLED}: dành cho huỷ lần nạp chưa trả (W4) — W2 chưa có đường nào đặt trạng thái này.
 */
public enum PointTopupStatus {
    PENDING,
    PAID,
    CANCELLED
}
