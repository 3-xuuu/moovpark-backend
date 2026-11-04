package com.moovpark.moovparkbackend.models.enums;

/**
 * Chu kỳ tính giá của một dòng báo giá. MONTHLY lấy giá tháng, YEARLY lấy tổng giá 12 tháng đã áp chiết khấu cấu trúc
 * của {@code plan_pricing} — không tự nhân 12 ở tầng báo giá, vì bảng giá có thể niêm yết giá năm tròn.
 */
public enum CrmBillingCycle {
    MONTHLY,
    YEARLY
}
