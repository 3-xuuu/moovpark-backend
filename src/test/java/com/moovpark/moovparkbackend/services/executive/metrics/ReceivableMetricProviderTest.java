package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReceivableMetricProviderTest {

    private TuitionChargeRepository tuitionChargeRepository;
    private ReceivableMetricProvider provider;

    @BeforeEach
    void setUp() {
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        provider = new ReceivableMetricProvider(tuitionChargeRepository);
    }

    private static ExecutiveScope scope(List<Integer> branchIds) {
        return ExecutiveScope.of(1, branchIds, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), "VND");
    }

    @Test
    void neverProducesPreviousValueOrDelta_evenWhenBranchHasOverdue() {
        // "Quá hạn" chỉ đọc được theo status HIỆN TẠI (không có lịch sử trạng
        // thái) — provider PHẢI dùng MetricCell.snapshot(), KHÔNG BAO GIỜ tự bịa
        // previousValue/deltaPercent (xem class javadoc + WHY comment ở repository
        // query). Một delta giả ở đây sẽ luôn thiên về "cải thiện" một cách sai lệch.
        TuitionChargeRepository.BranchAmountRow overdueRow = mock(TuitionChargeRepository.BranchAmountRow.class);
        when(overdueRow.getBranchId()).thenReturn(1);
        when(overdueRow.getCurValue()).thenReturn(new BigDecimal("2500000"));
        when(tuitionChargeRepository.aggregateOverdueSnapshotByBranch(anyList(), any(), any()))
                .thenReturn(List.of(overdueRow));

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1)));

        assertThat(result.get(1).value()).isEqualByComparingTo("2500000");
        assertThat(result.get(1).previousValue()).isNull();
        assertThat(result.get(1).deltaPercent()).isNull();
    }

    @Test
    void branchWithNoCharges_isMissing_notFakeZero() {
        when(tuitionChargeRepository.aggregateOverdueSnapshotByBranch(anyList(), any(), any()))
                .thenReturn(List.of());

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1, 2)));

        assertThat(result).isEmpty();
    }

    @Test
    void branchWithChargesButNoOverdue_isRealZero() {
        TuitionChargeRepository.BranchAmountRow zeroRow = mock(TuitionChargeRepository.BranchAmountRow.class);
        when(zeroRow.getBranchId()).thenReturn(1);
        when(zeroRow.getCurValue()).thenReturn(BigDecimal.ZERO);
        when(tuitionChargeRepository.aggregateOverdueSnapshotByBranch(anyList(), any(), any()))
                .thenReturn(List.of(zeroRow));

        Map<Integer, MetricCell> result = provider.compute(scope(List.of(1, 2)));

        assertThat(result.get(1).value()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result).doesNotContainKey(2);
    }

    @Test
    void direction_isLowerIsBetter() {
        assertThat(provider.direction())
                .isEqualTo(com.moovpark.moovparkbackend.services.executive.MetricDirection.LOWER_IS_BETTER);
    }
}
