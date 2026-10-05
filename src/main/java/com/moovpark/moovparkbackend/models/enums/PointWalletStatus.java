package com.moovpark.moovparkbackend.models.enums;

/**
 * {@code LOCKED}: khách báo mất điện thoại hoặc có dấu hiệu gian lận — ví đóng băng, không cộng
 * cũng không trừ điểm cho tới khi mở lại (docs/WALLET_POINTS_PLAN.md §4.3).
 */
public enum PointWalletStatus {
    ACTIVE,
    LOCKED
}
