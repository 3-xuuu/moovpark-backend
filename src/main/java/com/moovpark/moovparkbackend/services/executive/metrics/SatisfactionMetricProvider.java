package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.services.executive.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Đợt B: rating trung bình theo branch trong kỳ và kỳ liền trước. */
@Component
@RequiredArgsConstructor
public class SatisfactionMetricProvider implements BranchMetricProvider {
    private final ReviewRepository reviewRepository;

    @Override public MetricKey key() { return MetricKey.SATISFACTION; }
    @Override public MetricDirection direction() { return MetricDirection.HIGHER_IS_BETTER; }

    @Override
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        Map<Integer, MetricCell> result = new HashMap<>();
        for (ReviewRepository.BranchPeriodRatingRow row : reviewRepository.aggregateRatingByBranch(
                scope.branchIds(), scope.prevFrom(), scope.prevTo(), scope.from(), scope.to())) {
            if (row.getCurValue() == null) continue;
            BigDecimal current = BigDecimal.valueOf(row.getCurValue());
            BigDecimal previous = row.getPrevValue() == null ? null : BigDecimal.valueOf(row.getPrevValue());
            result.put(row.getBranchId(), MetricCell.of(current, previous));
        }
        return result;
    }
}
