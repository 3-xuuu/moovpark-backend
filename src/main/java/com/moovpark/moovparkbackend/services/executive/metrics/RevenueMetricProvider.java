package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        var currencies = revenueLedgerRepository.currencyGroupsForExecutiveTrend(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.to());
        if (currencies.size() > 1 || !currencies.isEmpty()
                && (currencies.get(0)[0] == null || !currencies.get(0)[0].equals(scope.currencyCode()))) {
            throw new BusinessException("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED",
                    "Matrix revenue contains mixed, unknown, or differently labeled currencies. Reconcile currency evidence before viewing this report.");
        }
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
