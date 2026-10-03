package com.moovpark.moovparkbackend.models.enums;

/**
 * Ai giữ ví điểm (docs/WALLET_POINTS_PLAN.md §3.1). {@code point_wallets.owner_id} trỏ tới
 * {@code parents.id} hoặc {@code teachers.id} theo giá trị này.
 *
 * <p>Ví của phụ huynh dùng chung cho cả nhà. Nhân viên chưa có ví ở bản đầu.</p>
 */
public enum PointWalletOwnerType {
    PARENT,
    TEACHER
}
