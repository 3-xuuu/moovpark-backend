package com.moovpark.moovparkbackend.services.executive;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 1 ô trong Branch Matrix — luôn mang đủ 3 thành phần theo
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §2.1: "1.2 tỷ · ▲8% · top 20%". Thiếu 1 trong 3
 * thì CEO không đọc được con số (không biết xu hướng / không biết chuẩn nội bộ).
 *
 * WHY previousValue/deltaPercent nullable (không phải 0)?
 * -> 0 là MỘT GIÁ TRỊ HỢP LỆ (chi nhánh không có gì kỳ trước → delta +∞% nếu ép
 *    tính). null nghĩa là "không tính được / không có ý nghĩa để tính" — vd
 *    {@code ReceivableMetricProvider} không suy được trạng thái LỊCH SỬ (chỉ có
 *    status HIỆN TẠI), nên cố tình không tạo delta giả. FE render "—" cho null,
 *    KHÔNG render "0%" (sai lệch nhận thức còn tệ hơn không có số).
 *
 * WHY percentile tách khỏi constructor chính (gán qua {@link #withPercentile})?
 * -> Percentile là so sánh CHÉO chi nhánh — chỉ {@link ExecutiveMatrixAssembler}
 *    (nắm được TOÀN BỘ map của 1 metric) mới tính được. 1 provider chỉ thấy
 *    từng chi nhánh nên không thể tự điền percentile của chính mình.
 */
public record MetricCell(
        BigDecimal value,
        BigDecimal previousValue,
        Double deltaPercent,
        Double percentile
) {

    /**
     * Factory chuẩn cho provider: tự tính deltaPercent từ value/previousValue.
     *
     * WHY chia cho {@code previousValue.abs()} thay vì previousValue thẳng?
     * -> Với metric có thể âm (ENROLLMENT_NET — chi nhánh đang co lại ở kỳ trước),
     *    chia cho số âm sẽ đảo dấu % một cách phản trực giác (từ -10 lên +5 phải
     *    đọc là "cải thiện", không phải một con số âm kỳ quặc). Chia biên độ
     *    tuyệt đối giữ đúng ngữ nghĩa "tăng/giảm bao nhiêu % so với quy mô kỳ trước".
     */
    public static MetricCell of(BigDecimal value, BigDecimal previousValue) {
        Double delta = null;
        if (previousValue != null && previousValue.compareTo(BigDecimal.ZERO) != 0) {
            delta = value.subtract(previousValue)
                    .divide(previousValue.abs(), 6, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .doubleValue();
        }
        return new MetricCell(value, previousValue, delta, null);
    }

    /** Snapshot-only factory (không có kỳ trước đáng tin — xem ReceivableMetricProvider). */
    public static MetricCell snapshot(BigDecimal value) {
        return new MetricCell(value, null, null, null);
    }

    /** Trả về bản sao đã gắn percentile — record immutable nên tạo instance mới. */
    public MetricCell withPercentile(double percentile) {
        return new MetricCell(value, previousValue, deltaPercent, percentile);
    }
}
