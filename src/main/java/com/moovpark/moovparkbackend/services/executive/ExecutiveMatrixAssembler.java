package com.moovpark.moovparkbackend.services.executive;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pivot output của N {@link com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider}
 * thành N dòng (1 dòng / branch) + tính percentile cho từng ô — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §2.1, §3.4.
 *
 * WHY tách khỏi ExecutiveDashboardServiceImpl?
 * -> Pivot + percentile là phép tính THUẦN (không chạm DB, không phụ thuộc
 *    CallerContext) — tách ra để unit-test bằng dữ liệu giả, không cần mock
 *    repository nào. Service layer chỉ lo orchestrate provider + resolve tên.
 */
@Component
public class ExecutiveMatrixAssembler {

    /**
     * @param raw         output thô của từng provider — percentile CHƯA có.
     * @param branchNames branchId → tên hiển thị, service layer resolve từ
     *                    PartnerRepository rồi truyền vào (assembler không chạm DB).
     */
    public List<BranchMatrixRow> assemble(ExecutiveScope scope,
                                           Map<MetricKey, Map<Integer, MetricCell>> raw,
                                           Map<Integer, String> branchNames) {
        // Percentile tính RIÊNG cho từng metric — so sánh chéo branch trong CÙNG 1
        // cột. Không bao giờ trộn giá trị giữa 2 metric khác đơn vị (VND vs số lượng).
        Map<MetricKey, Map<Integer, Double>> percentiles = new EnumMap<>(MetricKey.class);
        for (Map.Entry<MetricKey, Map<Integer, MetricCell>> entry : raw.entrySet()) {
            Map<Integer, BigDecimal> values = new HashMap<>();
            entry.getValue().forEach((branchId, cell) -> values.put(branchId, cell.value()));
            percentiles.put(entry.getKey(), computePercentiles(values));
        }

        List<BranchMatrixRow> rows = new ArrayList<>();
        for (Integer branchId : scope.branchIds()) {
            Map<MetricKey, MetricCell> metrics = new EnumMap<>(MetricKey.class);
            for (Map.Entry<MetricKey, Map<Integer, MetricCell>> entry : raw.entrySet()) {
                MetricCell cell = entry.getValue().get(branchId);
                if (cell == null) continue; // provider thiếu branch này — bỏ cột đó khỏi dòng, không giả 0
                Double pct = percentiles.get(entry.getKey()).get(branchId);
                metrics.put(entry.getKey(), pct == null ? cell : cell.withPercentile(pct));
            }
            rows.add(new BranchMatrixRow(
                    branchId,
                    branchNames.getOrDefault(branchId, "#" + branchId),
                    branchId.equals(scope.rootId()),
                    metrics));
        }
        return rows;
    }

    /**
     * Sắp theo giá trị GỐC của 1 metric (không dùng percentile — cùng thứ tự
     * nhưng value chính xác hơn khi có tie ở biên percentile).
     * Branch không có cột {@code sortKey} (provider chưa phủ hết) rơi xuống đáy.
     */
    public List<BranchMatrixRow> sortBy(List<BranchMatrixRow> rows, MetricKey sortKey, boolean descending) {
        Comparator<BigDecimal> valueOrder = descending
                ? Comparator.reverseOrder()
                : Comparator.naturalOrder();
        Comparator<BranchMatrixRow> byValue = Comparator.comparing(
                row -> {
                    MetricCell cell = row.metrics().get(sortKey);
                    return cell == null ? null : cell.value();
                },
                Comparator.nullsLast(valueOrder));
        return rows.stream()
                .sorted(byValue)
                .toList();
    }

    /**
     * Percentile rank 0-100 theo {@code compareTo} — 100 = giá trị cao nhất chuỗi.
     * <p>
     * WHY TreeMap (không phải {@code Stream.distinct()}/HashMap trên BigDecimal)?
     * -> {@code BigDecimal.equals()} phân biệt theo SCALE ("0" và "0.00" KHÔNG
     *    equals() dù compareTo = 0). Branch chưa phát sinh gì (seed BigDecimal.ZERO,
     *    scale 0) đứng cạnh branch DB trả về 0.00 (scale 2) sẽ bị tách thành 2 nhóm
     *    giả — lệch percentile của MỌI branch phía trên nhóm đó. TreeMap dùng
     *    compareTo cho cả thứ tự lẫn gộp khoá nên tránh được bẫy này.
     * <p>
     * WHY n ≤ 1 trả null cho mọi branch?
     * -> BRANCH_OWNER có scope chỉ 1 phần tử (chính họ) — không có gì để so sánh
     *    chéo, hiển thị "top X%" lúc này vô nghĩa hơn là hữu ích.
     */
    private Map<Integer, Double> computePercentiles(Map<Integer, BigDecimal> values) {
        int n = values.size();
        Map<Integer, Double> result = new HashMap<>();
        if (n <= 1) {
            values.keySet().forEach(id -> result.put(id, null));
            return result;
        }

        Map<BigDecimal, List<Integer>> byValue = new TreeMap<>();
        values.forEach((id, v) -> byValue.computeIfAbsent(v, k -> new ArrayList<>()).add(id));

        int rank = 0;
        for (Map.Entry<BigDecimal, List<Integer>> group : byValue.entrySet()) {
            List<Integer> ids = group.getValue();
            // Tie-break: rank TRUNG BÌNH của cả nhóm (quy ước percentile rank chuẩn)
            // — các branch cùng giá trị nhận CÙNG 1 percentile, không lệch theo thứ
            // tự duyệt ngẫu nhiên của map.
            double meanRank = rank + (ids.size() - 1) / 2.0;
            double pct = meanRank * 100.0 / (n - 1);
            for (Integer id : ids) {
                result.put(id, pct);
            }
            rank += ids.size();
        }
        return result;
    }
}
