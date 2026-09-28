package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.services.executive.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Đợt B: số lớp đang mở. Chưa gọi là fill-rate vì student_classes chưa đủ phủ. */
@Component
@RequiredArgsConstructor
public class CapacityMetricProvider implements BranchMetricProvider {
    private final ClassRepository classRepository;

    @Override public MetricKey key() { return MetricKey.CAPACITY; }
    @Override public MetricDirection direction() { return MetricDirection.NEUTRAL; }

    @Override
    public Map<Integer, MetricCell> compute(ExecutiveScope scope) {
        Map<Integer, MetricCell> result = new HashMap<>();
        for (ClassRepository.BranchCountRow row : classRepository.countOpenByBranch(scope.branchIds())) {
            result.put(row.getBranchId(), MetricCell.snapshot(BigDecimal.valueOf(row.getCurValue())));
        }
        return result;
    }
}
