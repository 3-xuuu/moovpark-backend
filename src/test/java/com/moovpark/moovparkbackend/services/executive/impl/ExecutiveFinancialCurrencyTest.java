package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.controllers.ExecutiveDashboardController;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.executive.*;
import com.moovpark.moovparkbackend.services.executive.metrics.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExecutiveFinancialCurrencyTest {
    private static final LocalDate FROM = LocalDate.of(2026, 9, 1), TO = LocalDate.of(2026, 9, 30);
    private static final ExecutiveScope SCOPE = ExecutiveScope.of(1, List.of(2), FROM, TO, "VND");
    private static final String DEBT_ERROR = "EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED";
    private static final String COST_ERROR = "EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED";
    private final TuitionChargeRepository charges = mock(TuitionChargeRepository.class);
    private final PayrollItemRepository payroll = mock(PayrollItemRepository.class);
    private final RevenueLedgerRepository ledger = mock(RevenueLedgerRepository.class);
    private final ReceivableMetricProvider debt = new ReceivableMetricProvider(charges);
    private final StaffCostRatioMetricProvider ratio = new StaffCostRatioMetricProvider(payroll, ledger);

    @Test
    void debtPreservesSnapshotAndExactScopeWithoutPreviousTrend() {
        when(charges.currencyGroupsForOverdueSnapshot(List.of(2), TO)).thenReturn(groups("VND"));
        var row = mock(TuitionChargeRepository.BranchAmountRow.class);
        when(row.getBranchId()).thenReturn(2); when(row.getCurValue()).thenReturn(new BigDecimal("2500000"));
        when(charges.aggregateOverdueSnapshotByBranch(List.of(2), FROM, TO)).thenReturn(List.of(row));
        var cell = debt.compute(SCOPE).get(2);
        assertThat(cell.value()).isEqualByComparingTo("2500000");
        assertThat(cell.previousValue()).isNull(); assertThat(cell.deltaPercent()).isNull();
        var order = inOrder(charges);
        order.verify(charges).currencyGroupsForOverdueSnapshot(List.of(2), TO);
        order.verify(charges).aggregateOverdueSnapshotByBranch(List.of(2), FROM, TO);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "USD"})
    void debtRejectsUnknownOrMislabeledSingletonBeforeSumming(String currency) {
        when(charges.currencyGroupsForOverdueSnapshot(List.of(2), TO)).thenReturn(groups(currency));
        error(() -> debt.compute(SCOPE), DEBT_ERROR);
        verify(charges, never()).aggregateOverdueSnapshotByBranch(any(), any(), any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"USD"})
    void debtRejectsMixedEvidenceEvenIfOneGroupIsVnd(String other) {
        when(charges.currencyGroupsForOverdueSnapshot(List.of(2), TO))
                .thenReturn(List.of(new Object[]{"VND", 1L}, new Object[]{other, 1L}));
        error(() -> debt.compute(SCOPE), DEBT_ERROR);
        verify(charges, never()).aggregateOverdueSnapshotByBranch(any(), any(), any());
    }

    @Test
    void emptyEvidencePreservesMissingAndExistingZeroRows() {
        assertThat(debt.compute(SCOPE)).isEmpty();
        var row = mock(TuitionChargeRepository.BranchAmountRow.class);
        when(row.getBranchId()).thenReturn(2); when(row.getCurValue()).thenReturn(BigDecimal.ZERO);
        when(charges.aggregateOverdueSnapshotByBranch(List.of(2), FROM, TO)).thenReturn(List.of(row));
        assertThat(debt.compute(SCOPE).get(2).value()).isZero();
        assertThat(ratio.compute(SCOPE)).isEmpty();
    }

    @Test
    void compatibleSourcesPreserveCurrentPriorRatioAndDelta() {
        compatible();
        var cost = mock(PayrollItemRepository.BranchAmountRow.class);
        when(cost.getBranchId()).thenReturn(2); when(cost.getCurValue()).thenReturn(new BigDecimal("250"));
        when(cost.getPrevValue()).thenReturn(new BigDecimal("100"));
        when(payroll.aggregateCostByBranch(List.of(2), SCOPE.prevFrom().toLocalDate(), SCOPE.prevTo().toLocalDate(), FROM, TO))
                .thenReturn(List.of(cost));
        var revenue = mock(RevenueLedgerRepository.BranchAmountRow.class);
        when(revenue.getBranchId()).thenReturn(2); when(revenue.getCurValue()).thenReturn(new BigDecimal("1000"));
        when(revenue.getPrevValue()).thenReturn(new BigDecimal("500"));
        when(ledger.aggregateGrossByBranch(1, List.of(2), SCOPE.prevFrom(), SCOPE.from(), SCOPE.to(), SCOPE.prevTo()))
                .thenReturn(List.of(revenue));
        var cell = ratio.compute(SCOPE).get(2);
        assertThat(cell.value()).isEqualByComparingTo("25");
        assertThat(cell.previousValue()).isEqualByComparingTo("20");
        assertThat(cell.deltaPercent()).isEqualTo(25d);
        var order = inOrder(payroll, ledger);
        order.verify(payroll).currencyGroupsForExecutiveCost(List.of(2), SCOPE.prevFrom().toLocalDate(), TO);
        order.verify(ledger).currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to());
        order.verify(payroll).aggregateCostByBranch(any(), any(), any(), any(), any());
        order.verify(ledger).aggregateGrossByBranch(any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "USD"})
    void eitherRatioSourceRejectsUnknownOrMislabeledCurrencyBeforeBothAggregates(String currency) {
        for (boolean costSource : new boolean[]{true, false}) {
            compatible();
            if (costSource) when(payroll.currencyGroupsForExecutiveCost(any(), any(), any())).thenReturn(groups(currency));
            else when(ledger.currencyGroupsForExecutiveTrend(any(), any(), any(), any())).thenReturn(groups(currency));
            error(() -> ratio.compute(SCOPE), COST_ERROR);
        }
        verify(payroll, never()).aggregateCostByBranch(any(), any(), any(), any(), any());
        verify(ledger, never()).aggregateGrossByBranch(any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"USD"})
    void eitherRatioSourceRejectsMixedEvidence(String other) {
        for (boolean costSource : new boolean[]{true, false}) {
            compatible(); var mixed = List.of(new Object[]{"VND", 1L}, new Object[]{other, 1L});
            if (costSource) when(payroll.currencyGroupsForExecutiveCost(any(), any(), any())).thenReturn(mixed);
            else when(ledger.currencyGroupsForExecutiveTrend(any(), any(), any(), any())).thenReturn(mixed);
            error(() -> ratio.compute(SCOPE), COST_ERROR);
        }
        verify(payroll, never()).aggregateCostByBranch(any(), any(), any(), any(), any());
        verify(ledger, never()).aggregateGrossByBranch(any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(classes = {ReceivableMetricProvider.class, StaffCostRatioMetricProvider.class})
    void providerDeclaresItsOwnRepeatableReadSnapshot(Class<?> type) throws Exception {
        var tx = type.getMethod("compute", ExecutiveScope.class).getAnnotation(Transactional.class);
        assertThat(tx).isNotNull(); assertThat(tx.readOnly()).isTrue();
        assertThat(tx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(tx.isolation()).isEqualTo(Isolation.REPEATABLE_READ);
    }

    @ParameterizedTest
    @ValueSource(strings = {"branch-matrix", "overview", "branch-matrix.xlsx", "branch-matrix.pdf"})
    void bothCurrencyErrorsReachAllHttpConsumersThroughRealAsyncFailure(String route) throws Exception {
        for (boolean debtSource : new boolean[]{true, false}) {
            BranchMetricProvider provider = debtSource ? debt : ratio;
            if (debtSource) when(charges.currencyGroupsForOverdueSnapshot(any(), any())).thenReturn(groups("USD"));
            else when(payroll.currencyGroupsForExecutiveCost(any(), any(), any())).thenReturn(groups("USD"));
            var contexts = mock(CallerContextService.class);
            when(contexts.resolve(any())).thenReturn(new CallerContext(CallerContext.Persona.ROOT_OWNER,
                    1, 1, true, null, null, true, "HQ", "HQ", List.of(2), null, null, List.of()));
            var partners = mock(PartnerRepository.class);
            when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).name("HQ")
                    .type(PartnerType.CENTER).country("VN").build()));
            when(partners.findAllById(List.of(2))).thenReturn(List.of(Partner.builder().id(2).name("Alpha")
                    .type(PartnerType.PARTNER).country("VN").build()));
            var runner = mock(ExecutiveMetricRunner.class);
            when(runner.runAsync(any(), any())).thenAnswer(call -> CompletableFuture.supplyAsync(
                    () -> Map.entry(provider.key(), provider.compute(call.getArgument(1)))));
            var service = new ExecutiveDashboardServiceImpl(contexts, partners, new ExecutiveMatrixAssembler(),
                    List.of(provider), runner, mock(KpiTargetRepository.class), ledger,
                    mock(ReviewRepository.class), mock(RegistrationRequestRepository.class), payroll);
            var pdf = mock(PdfRenderSupport.class);
            var exports = new ExecutiveDashboardExportService(service, pdf);
            var mvc = MockMvcBuilders.standaloneSetup(new ExecutiveDashboardController(service, exports))
                    .setControllerAdvice(new GlobalExceptionHandler()).build();
            mvc.perform(get("/api/executive/" + route).param("fromDate", FROM.toString()).param("toDate", TO.toString())
                            .principal(() -> "test"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value(debtSource ? DEBT_ERROR : COST_ERROR));
            verifyNoInteractions(pdf);
        }
    }

    private void compatible() {
        when(payroll.currencyGroupsForExecutiveCost(any(), any(), any())).thenReturn(groups("VND"));
        when(ledger.currencyGroupsForExecutiveTrend(any(), any(), any(), any())).thenReturn(groups("VND"));
    }
    private static List<Object[]> groups(String code) { return Collections.singletonList(new Object[]{code, 1L}); }
    private static void error(org.assertj.core.api.ThrowableAssert.ThrowingCallable action, String code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
