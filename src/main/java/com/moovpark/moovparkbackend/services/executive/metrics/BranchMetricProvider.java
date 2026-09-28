package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;

import java.util.Map;

/**
 * 1 trục trong Branch Matrix — Strategy Pattern (xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.1/§3.2).
 *
 * WHY {@code compute} nhận NGUYÊN scope (N branch) và trả Map, KHÔNG BAO GIỜ
 * 1 branchId?
 * -> Ép về mặt KIỂU DỮ LIỆU rằng implementation không thể viết
 *    {@code for (id : branchIds) repository.query(id)}. Với chuỗi 40 chi nhánh
 *    × 8 trục, khác biệt là 8 query so với 640 query. Đây là cách duy nhất chặn
 *    N+1 có hệ thống thay vì trông chờ code review bắt được — xem
 *    RevenueMetricProvider để thấy dạng đúng (1 native query, GROUP BY).
 *
 * WHY provider không tự điền {@code MetricCell.percentile}?
 * -> Percentile là so sánh chéo giữa các branch trong CÙNG 1 metric — chỉ
 *    {@link com.moovpark.moovparkbackend.services.executive.ExecutiveMatrixAssembler}
 *    (nắm toàn bộ map trả về) mới tính được sau khi provider chạy xong.
 */
public interface BranchMetricProvider {

    MetricKey key();

    MetricDirection direction();

    /**
     * @return map branchId → MetricCell (percentile = null, assembler sẽ điền).
     *         Chi nhánh không có dòng nguồn trong phạm vi tính PHẢI vắng khỏi map;
     *         đó là contract "không có dữ liệu" để assembler loại khỏi percentile
     *         và FE hiện "—". Nếu có dòng nguồn nhưng aggregate thật sự bằng 0,
     *         provider PHẢI trả MetricCell(value=0) để giữ nghĩa "số 0 thật".
     */
    Map<Integer, MetricCell> compute(ExecutiveScope scope);
}
