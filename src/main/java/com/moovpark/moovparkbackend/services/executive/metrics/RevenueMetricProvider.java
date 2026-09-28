package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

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
        // Không seed 0 cho branch không có ledger row. "Không có giao dịch" khác
        // "có giao dịch nhưng tổng ròng bằng 0": query GROUP BY vẫn trả trường hợp
        // thứ hai, còn trường hợp đầu phải vắng khỏi map để FE hiện "—" và assembler
        // loại khỏi percentile (A.1, docs §2.6).
        Map<Integer, MetricCell> result = new HashMap<>();
        for (RevenueLedgerRepository.BranchAmountRow row : revenueLedgerRepository.aggregateGrossByBranch(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.from(), scope.to(), scope.prevTo())) {
            result.put(row.getBranchId(), MetricCell.of(row.getCurValue(), row.getPrevValue()));
        }
        return result;
    }
}
