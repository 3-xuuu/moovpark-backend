package com.moovpark.moovparkbackend.services.executive.metrics;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.executive.CurrencyEvidence;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-E-18: ?currency= shows one currency, no FX, previous period read in the same currency. */
class RevenueMetricProviderCurrencyFilterTest {

    private final RevenueLedgerRepository repo = mock(RevenueLedgerRepository.class);
    private final RevenueMetricProvider provider = new RevenueMetricProvider(repo);
    private final ExecutiveScope usd = ExecutiveScope.of(1, List.of(1), LocalDate.of(2026, 9, 1),
            LocalDate.of(2026, 9, 30), "VND").inCurrency("USD");

    private static RevenueLedgerRepository.BranchAmountRow row(String cur, String prev) {
        var r = mock(RevenueLedgerRepository.BranchAmountRow.class);
        when(r.getBranchId()).thenReturn(1);
        when(r.getCurValue()).thenReturn(new BigDecimal(cur));
        when(r.getPrevValue()).thenReturn(new BigDecimal(prev));
        return r;
    }

    @Test
    void filteredView_acceptsMixedKnownCurrencies_andComputesDeltaInThatCurrency() {
        when(repo.currencyGroupsForExecutiveTrend(any(), anyList(), any(), any()))
                .thenReturn(List.of(new Object[]{"USD", 3L}, new Object[]{"VND", 5L}));
        var branchRow = row("150", "100");
        when(repo.aggregateGrossByBranch(any(), anyList(), any(), any(), any(), any(), eq("USD")))
                .thenReturn(List.of(branchRow));

        Map<Integer, MetricCell> result = provider.compute(usd);

        assertThat(result.get(1).previousValue()).isEqualByComparingTo("100");
        assertThat(result.get(1).deltaPercent()).isEqualTo(50.0);
        // the unfiltered (all-currency) aggregate must never be consulted for a filtered view
        verify(repo, never()).aggregateGrossByBranch(any(), anyList(), any(), any(), any(), any());
    }

    @Test
    void filteredView_deltaIsNullOnlyWhenPreviousIsZero() {
        when(repo.currencyGroupsForExecutiveTrend(any(), anyList(), any(), any()))
                .thenReturn(java.util.Collections.singletonList(new Object[]{"USD", 3L}));
        var branchRow = row("150", "0");
        when(repo.aggregateGrossByBranch(any(), anyList(), any(), any(), any(), any(), eq("USD")))
                .thenReturn(List.of(branchRow));

        MetricCell cell = provider.compute(usd).get(1);

        assertThat(cell.previousValue()).isEqualByComparingTo("0");
        assertThat(cell.deltaPercent()).isNull();
    }

    @Test
    void filteredView_stillRefusesUnlabeledRows() {
        when(repo.currencyGroupsForExecutiveTrend(any(), anyList(), any(), any()))
                .thenReturn(List.of(new Object[]{null, 1L}, new Object[]{"USD", 3L}));

        assertThatThrownBy(() -> provider.compute(usd)).isInstanceOf(BusinessException.class);
    }

    @Test
    void defaultView_stillRefusesMixedCurrencies() {
        when(repo.currencyGroupsForExecutiveTrend(any(), anyList(), any(), any()))
                .thenReturn(List.of(new Object[]{"USD", 3L}, new Object[]{"VND", 5L}));
        var plain = ExecutiveScope.of(1, List.of(1), LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), "VND");

        assertThatThrownBy(() -> provider.compute(plain)).isInstanceOf(BusinessException.class);
    }

    @Test
    void normalizeFilter_isCaseInsensitive_blankMeansNone_invalidIs400() {
        assertThat(CurrencyEvidence.normalizeFilter(" usd ")).isEqualTo("USD");
        assertThat(CurrencyEvidence.normalizeFilter("  ")).isNull();
        assertThat(CurrencyEvidence.normalizeFilter(null)).isNull();
        assertThatThrownBy(() -> CurrencyEvidence.normalizeFilter("US1")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> CurrencyEvidence.normalizeFilter("DOLLAR")).isInstanceOf(BusinessException.class);
    }
}
