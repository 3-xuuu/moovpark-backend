package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

/** Đợt B: payroll cost / gross revenue (%), chỉ trả khi cả cost và revenue có dữ liệu. */
@Component
@RequiredArgsConstructor
public class StaffCostRatioMetricProvider implements BranchMetricProvider {
    private final PayrollItemRepository payrollItemRepository;
    private final RevenueLedgerRepository revenueLedgerRepository;

    @Override public MetricKey key() { return MetricKey.STAFF_COST_RATIO; }
    @Override public MetricDirection direction() { return MetricDirection.LOWER_IS_BETTER; }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        requireCurrency(payrollItemRepository.currencyGroupsForExecutiveCost(
                scope.branchIds(), scope.prevFrom().toLocalDate(), scope.to().toLocalDate()), scope.currencyCode());
        requireCurrency(revenueLedgerRepository.currencyGroupsForExecutiveTrend(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.to()), scope.currencyCode());
        Map<Integer, PayrollItemRepository.BranchAmountRow> costs = new HashMap<>();
        for (PayrollItemRepository.BranchAmountRow row : payrollItemRepository.aggregateCostByBranch(
                scope.branchIds(), scope.prevFrom().toLocalDate(), scope.prevTo().toLocalDate(),
                scope.from().toLocalDate(), scope.to().toLocalDate())) {
            costs.put(row.getBranchId(), row);
        }

        Map<Integer, RevenueLedgerRepository.BranchAmountRow> revenues = new HashMap<>();
        for (RevenueLedgerRepository.BranchAmountRow row : revenueLedgerRepository.aggregateGrossByBranch(
                scope.rootId(), scope.branchIds(), scope.prevFrom(), scope.from(), scope.to(), scope.prevTo())) {
            revenues.put(row.getBranchId(), row);
        }

        Map<Integer, MetricCell> result = new HashMap<>();
        costs.forEach((branchId, cost) -> {
            RevenueLedgerRepository.BranchAmountRow revenue = revenues.get(branchId);
            if (revenue == null || revenue.getCurValue() == null || revenue.getCurValue().signum() <= 0) return;
            BigDecimal current = percent(cost.getCurValue(), revenue.getCurValue());
            BigDecimal previous = revenue.getPrevValue() != null && revenue.getPrevValue().signum() > 0
                    ? percent(cost.getPrevValue(), revenue.getPrevValue()) : null;
            result.put(branchId, MetricCell.of(current, previous));
        });
        return result;
    }

    /** Shared with the staff-cost trend so the matrix and the trend stop on exactly the same evidence. */
    public static void requireCurrency(java.util.List<Object[]> currencies, String expected) {
        if (currencies.size() > 1 || !currencies.isEmpty()
                && (currencies.get(0)[0] == null || !currencies.get(0)[0].equals(expected))) {
            throw new BusinessException("EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED",
                    "Staff cost ratio sources contain mixed, unknown, or differently labeled currencies. Reconcile currency evidence before viewing this report.");
        }
    }

    private static BigDecimal percent(BigDecimal cost, BigDecimal revenue) {
        return cost.multiply(BigDecimal.valueOf(100)).divide(revenue, 4, RoundingMode.HALF_UP);
    }
}
