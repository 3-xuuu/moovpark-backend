package com.moovpark.moovparkbackend.services.executive;

import java.util.Map;

/**
 * 1 dòng trong Branch Matrix = 1 chi nhánh (hoặc chính root — xem {@code isRoot}).
 *
 * WHY {@code isRoot} thay vì để FE tự đoán qua so sánh id?
 * -> Root xuất hiện như 1 "branch" khi nó tự phát sinh doanh thu trực tiếp
 *    (MoovPass standalone — xem RevenueMetricProvider). FE cần biết để label khác
 *    ("Trực tiếp {rootName}" thay vì tên 1 zone cụ thể) — domain knowledge này
 *    thuộc BE, không nên suy luận lại ở FE.
 */
public record BranchMatrixRow(
        Integer branchId,
        String branchName,
        boolean isRoot,
        Map<MetricKey, MetricCell> metrics
) {
}
