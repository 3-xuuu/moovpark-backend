package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái kỳ lương tháng. Chuyển tiếp một chiều:
 * DRAFT → LOCKED → APPROVED → PAID.
 *
 * <p>DRAFT: còn sửa được dòng lương tự do. LOCKED: chốt số, chỉ còn ghi
 * ADJUSTMENT (không sửa dòng cũ). APPROVED: chủ trường/kế toán duyệt chi.
 * PAID: đã chi thực tế, kỳ đóng băng hoàn toàn.</p>
 */
public enum PayrollPeriodStatus {
    DRAFT,
    LOCKED,
    APPROVED,
    PAID
}
