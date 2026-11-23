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
        if (scope.currencyFiltered()) {
            // ?currency= : per-currency view, so several KNOWN currencies are fine; unlabeled rows can't be placed in any.
            com.moovpark.moovparkbackend.services.executive.CurrencyEvidence.requireNoUnknown(currencies,
                    "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED",
                    "Matrix revenue contains rows with unknown currency. Reconcile currency evidence before viewing this report.");
        } else {
            com.moovpark.moovparkbackend.services.executive.CurrencyEvidence.requireSingle(currencies,
                    scope.currencyCode(), "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED",
                    "Matrix revenue contains mixed, unknown, or differently labeled currencies. Reconcile currency evidence before viewing this report.");
        }
        // Không seed 0 cho branch không có ledger row. "Không có giao dịch" khác
        // "có giao dịch nhưng tổng ròng bằng 0": query GROUP BY vẫn trả trường hợp
        // thứ hai, còn trường hợp đầu phải vắng khỏi map để FE hiện "—" và assembler
        // loại khỏi percentile (A.1, docs §2.6).
        Map<Integer, MetricCell> result = new HashMap<>();
        // Same currency for current AND previous period, so deltaPercent never compares two currencies.
        var rows = scope.currencyFiltered()
                ? revenueLedgerRepository.aggregateGrossByBranch(scope.rootId(), scope.branchIds(), scope.prevFrom(),
                        scope.from(), scope.to(), scope.prevTo(), scope.currencyCode())
                : revenueLedgerRepository.aggregateGrossByBranch(scope.rootId(), scope.branchIds(), scope.prevFrom(),
                        scope.from(), scope.to(), scope.prevTo());
        for (RevenueLedgerRepository.BranchAmountRow row : rows) {
            result.put(row.getBranchId(), MetricCell.of(row.getCurValue(), row.getPrevValue()));
        }
        return result;
    }
}
