package com.moovpark.moovparkbackend.models.enums;

/**
 * Kênh nạp điểm (docs/WALLET_POINTS_PLAN.md §4.1).
 *
 * <ul>
 *   <li>{@code APP}: khách tự nạp trên app — trả qua cổng của tổ hợp, hoặc chuyển khoản + ảnh.</li>
 *   <li>{@code COUNTER}: lễ tân / kế toán / chủ tổ hợp thu tiền tại quầy và nạp ngay.</li>
 * </ul>
 */
public enum PointTopupChannel {
    APP,
    COUNTER
}
