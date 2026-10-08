package com.moovpark.moovparkbackend.models.enums;

/**
 * {@code PENDING}: đã tạo, chờ tiền. {@code PAID}: tiền đã vào, điểm đã cộng, có hoá đơn.
 * {@code CANCELLED}: huỷ lần nạp chưa trả (khách huỷ, job dọn, đóng ví).
 * {@code VOIDED}: lần nạp đã trả nhưng nhân viên nạp nhầm — chủ / kế toán huỷ, trừ lại điểm, đảo doanh thu (§7.17).
 */
public enum PointTopupStatus {
    PENDING,
    PAID,
    CANCELLED,
    VOIDED
}
