package com.moovpark.moovparkbackend.models.enums;

/**
 * Kết quả tiền của một lần rút lớp (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6). Nền tảng không tự đẩy tiền về qua cổng.
 */
public enum ExitOutcome {
    /** Mặc định: giữ doanh thu, buổi còn lại mất quyền dùng. */
    NO_REFUND,
    /** Legacy request alias; new exits normalize this to TUITION_CREDIT. */
    WALLET_CREDIT,
    /** Money restricted to tuition, independent of the points program. */
    TUITION_CREDIT,
    /** Trung tâm đã hoàn tiền ngoài hệ thống; hệ thống chỉ ghi nhận. Chỉ chủ trung tâm chọn. */
    REFUNDED_OUTSIDE
}
