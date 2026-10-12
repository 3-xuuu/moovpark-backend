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
    COUNTER,
    /**
     * Tín dụng từ rút lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6): trung tâm quy đổi phần học phí chưa dùng thành điểm
     * trong ví phụ huynh. Không có thu tiền mới, không có hoá đơn.
     */
    CREDIT
}
