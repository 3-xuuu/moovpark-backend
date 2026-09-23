package com.moovpark.moovparkbackend.services.executive;

/**
 * 1 trục trong Branch Matrix — xem docs/EXECUTIVE_DASHBOARD_PLAN.md §2.
 *
 * WHY chỉ 3 giá trị ở Đợt A (không khai sẵn cả 8)?
 * -> Enum không có provider tương ứng là dead code — thêm nhầm cảm giác
 *    "đã làm" trong khi {@link com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider}
 *    chưa tồn tại. Đợt B thêm ATTENDANCE/CAPACITY/PIPELINE/PAYROLL_COST/SATISFACTION
 *    cùng lúc với provider của chúng — 1 dòng enum + 1 file provider, không sửa
 *    {@link ExecutiveMatrixAssembler}/{@link com.moovpark.moovparkbackend.services.executive.impl.ExecutiveDashboardServiceImpl}.
 */
public enum MetricKey {
    /** Tổng gross revenue trong kỳ — xem RevenueMetricProvider. */
    REVENUE,
    /** Công nợ quá hạn (snapshot) — xem ReceivableMetricProvider. */
    RECEIVABLE_OVERDUE,
    /** Sĩ số ròng (new − churn) trong kỳ — xem EnrollmentMetricProvider. */
    ENROLLMENT_NET
}
