package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StaffCostRatioMetricProviderTest {
    final PayrollItemRepository costs=mock(PayrollItemRepository.class);
    final RevenueLedgerRepository revenues=mock(RevenueLedgerRepository.class);
    final StaffCostRatioMetricProvider provider=new StaffCostRatioMetricProvider(costs,revenues);
    final ExecutiveScope scope=ExecutiveScope.of(1,List.of(2),LocalDate.of(2026,9,1),LocalDate.of(2026,9,30),"VND");
    private void amounts(String current,String previous) {
        var cost=mock(PayrollItemRepository.BranchAmountRow.class);
        when(cost.getBranchId()).thenReturn(2);when(cost.getCurValue()).thenReturn(new BigDecimal("250"));
        when(cost.getPrevValue()).thenReturn(new BigDecimal("100"));
        when(costs.aggregateCostByBranch(anyList(),any(),any(),any(),any())).thenReturn(List.of(cost));
        var revenue=mock(RevenueLedgerRepository.BranchAmountRow.class);
        when(revenue.getBranchId()).thenReturn(2);when(revenue.getCurValue()).thenReturn(new BigDecimal(current));
        when(revenue.getPrevValue()).thenReturn(new BigDecimal(previous));
        when(revenues.aggregateGrossByBranch(any(),anyList(),any(),any(),any(),any())).thenReturn(List.of(revenue));
    }
    @Test void positiveNetRevenueProducesExactCurrentAndPriorCostRatios() {
        amounts("1000","500");var cell=provider.compute(scope).get(2);
        assertThat(cell.value()).isEqualByComparingTo("25");assertThat(cell.previousValue()).isEqualByComparingTo("20");
        assertThat(cell.deltaPercent()).isEqualTo(25d);
    }
    @Test void zeroOrNegativeCurrentNetRevenueHasNoCostRatio() {
        amounts("0","500");assertThat(provider.compute(scope)).doesNotContainKey(2);
        amounts("-1000","500");assertThat(provider.compute(scope)).doesNotContainKey(2);
    }
    @Test void nonpositivePriorNetRevenueDoesNotInventAPercentageOrTrend() {
        amounts("1000","-500");var cell=provider.compute(scope).get(2);
        assertThat(cell.value()).isEqualByComparingTo("25");assertThat(cell.previousValue()).isNull();assertThat(cell.deltaPercent()).isNull();
        amounts("1000","0");assertThat(provider.compute(scope).get(2).previousValue()).isNull();
    }
}
