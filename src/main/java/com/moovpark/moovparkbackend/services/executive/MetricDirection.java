package com.moovpark.moovparkbackend.services.executive;

/**
 * "Cao thì tốt hay xấu?" cho 1 {@link MetricKey} — BE quyết định 1 lần, FE render
 * heatmap theo đây thay vì hardcode switch-case (xem docs/EXECUTIVE_DASHBOARD_PLAN.md
 * §4.4 "Chỉ tô màu trục có hướng tốt/xấu rõ ràng").
 *
 * WHY đưa vào response thay vì để FE tự biết?
 * -> Domain knowledge ("công nợ cao là xấu") thuộc về business logic, không phải
 *    UI. Để FE hardcode thì thêm 1 metric ở Đợt B lại phải sửa FE lẫn BE — đặt ở
 *    đây thì Đợt B chỉ cần provider khai đúng direction, FE tự render đúng.
 */
public enum MetricDirection {
    /** Doanh thu, sĩ số ròng — chi nhánh có giá trị cao đứng đầu bảng xếp hạng. */
    HIGHER_IS_BETTER,
    /** Công nợ quá hạn — chi nhánh có giá trị cao là chi nhánh có vấn đề. */
    LOWER_IS_BETTER,
    /** Chưa có tín hiệu tốt/xấu rõ ràng (vd sĩ số tuyệt đối — cao có thể là vượt công suất). */
    NEUTRAL
}
