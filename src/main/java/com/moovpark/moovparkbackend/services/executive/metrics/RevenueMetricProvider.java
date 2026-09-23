package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Trục "Doanh thu" (gross) của Branch Matrix — xem
 * docs/EXECUTIVE_DASHBOARD_PLAN.md §2 dòng 1 + §3.3.
 */
@Component
@RequiredArgsConstructor
public class RevenueMetricProvider implements BranchMetricProvider {

    private final RevenueLedgerRepository revenueLedgerRepository;

    @Override
    public MetricKey key() {
        return MetricKey.REVENUE;
    }

    @Override
    public MetricDirection direction() {
        return MetricDirection.HIGHER_IS_BETTER;
    }

    @Override
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        // Điền 0 cho MỌI branch trong scope trước — GROUP BY không sinh row cho
        // branch không có entry nào trong revenue_ledger ở cả 2 kỳ. Thiếu bước này
        // thì branch "im lặng" biến mất khỏi bảng thay vì hiện 0 (xem
        // BranchMetricProvider#compute javadoc).
        Map<Integer, MetricCell> result = new HashMap<>();
        for (Integer branchId : scope.branchIds()) {
            result.put(branchId, MetricCell.of(BigDecimal.ZERO, BigDecimal.ZERO));
        }

        for (RevenueLedgerRepository.BranchAmountRow row : revenueLedgerRepository.aggregateGrossByBranch(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.from(), scope.to(), scope.prevTo())) {
            result.put(row.getBranchId(), MetricCell.of(row.getCurValue(), row.getPrevValue()));
        }
        return result;
    }
}
