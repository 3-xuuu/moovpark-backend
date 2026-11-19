package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.royalty.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SettlementCurrencyTest {
    private static final int ROOT = 1, BRANCH = 2, OTHER = 3;
    private static final String PERIOD = "2026-09";
    private static final LocalDateTime FROM = LocalDateTime.of(2026, 9, 1, 0, 0);
    private static final LocalDateTime TO = LocalDateTime.of(2026, 9, 30, 0, 0).with(LocalTime.MAX);
    private final User caller = new User();
    private RevenueLedgerRepository ledger;
    private BranchSettlementPeriodRepository periods;
    private PartnerRepository partners;
    private CallerContextService contexts;
    private SettlementServiceImpl service;
    private Partner root, branch;

    @BeforeEach
    void setup() {
        ledger = mock(RevenueLedgerRepository.class);
        periods = mock(BranchSettlementPeriodRepository.class);
        partners = mock(PartnerRepository.class);
        contexts = mock(CallerContextService.class);
        service = new SettlementServiceImpl(contexts, ledger, periods, partners,
                mock(RoyaltyPeriodRepository.class), mock(RoyaltyService.class),
                mock(PlatformFeeCalculator.class), new OperatingUnitService(partners));
        root = partner(ROOT, null);
        branch = partner(BRANCH, ROOT);
        when(partners.findById(ROOT)).thenReturn(Optional.of(root));
        when(partners.findById(BRANCH)).thenReturn(Optional.of(branch));
        when(partners.findAllById(any())).thenReturn(List.of(branch));
        actor(false);
    }

    @Test
    void branchUsesUsdEvidenceAndKeepsAllMoneyFields() {
        branchMoney("USD");
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("USD");
        assertThat(report.scope()).isEqualTo("BRANCH");
        assertThat(report.rootOwnGross()).isNull();
        assertThat(report.totalSellerGross()).isEqualByComparingTo("100");
        assertThat(report.totalCommission()).isEqualByComparingTo("7");
        assertThat(report.totalHeldByRoot()).isEqualByComparingTo("100");
        assertThat(report.totalNetTransfer()).isEqualByComparingTo("93");
        assertThat(report.branches()).singleElement().satisfies(row -> {
            assertThat(row.collected()).isEqualByComparingTo("100");
            assertThat(row.heldByBranch()).isZero();
            assertThat(row.unknownCustody()).isZero();
            assertThat(row.netTransfer()).isEqualByComparingTo("93");
            assertThat(row.direction()).isEqualTo(SettlementDirection.ROOT_PAYS_BRANCH);
            assertThat(row.status()).isEqualTo(SettlementStatus.OPEN);
        });
        verify(ledger).currencyGroupsZone(BRANCH, FROM, TO);
        verify(ledger, never()).settlementCurrencyGroupsComplex(anyInt(), any(), any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"VND"})
    void branchRejectsUsdMixedWithAnotherOrUnknownCurrency(String currency) {
        when(ledger.currencyGroupsZone(BRANCH, FROM, TO)).thenReturn(List.of(
                new Object[]{"USD", 2L}, new Object[]{currency, 1L}));
        review(() -> service.getBranchSettlement(caller, PERIOD));
        verify(ledger, never()).settlementForBranch(anyInt(), any(), any());
    }

    @Test
    void branchRejectsOnlyUnknownEvenWhenAmountsAreZero() {
        when(ledger.currencyGroupsZone(BRANCH, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{null, 1L}));
        review(() -> service.getBranchSettlement(caller, PERIOD));
        verify(ledger, never()).custodyZone(anyInt(), any(), any(), any(), any());
    }

    @Test
    void rootCombinesSameCurrencyEvidenceIncludingItsOwnSales() {
        actor(true);
        rootMoney();
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO)).thenReturn(List.of(
                new Object[]{BRANCH, "USD", 2L}, new Object[]{null, "USD", 1L}));
        when(ledger.rootOwnSalesComplex(ROOT, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{null, new BigDecimal("25"), 1L}));
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("USD");
        assertThat(report.rootOwnGross()).isEqualByComparingTo("25");
        assertThat(report.totalSellerGross()).isEqualByComparingTo("100");
        assertThat(report.totalCommission()).isEqualByComparingTo("7");
        assertThat(report.totalNetTransfer()).isEqualByComparingTo("93");
        verify(ledger).settlementCurrencyGroupsComplex(ROOT, FROM, TO);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"VND"})
    void rootOwnSalesCannotIntroduceUnknownOrDifferentCurrency(String currency) {
        actor(true);
        rootMoney();
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO)).thenReturn(List.of(
                new Object[]{BRANCH, "USD", 2L}, new Object[]{null, currency, 1L}));
        review(() -> service.getBranchSettlement(caller, PERIOD));
    }

    @Test
    void rootRejectsDifferentCurrenciesAcrossOpenBranches() {
        actor(true);
        when(partners.findAllById(any())).thenReturn(List.of(branch, partner(OTHER, ROOT)));
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO)).thenReturn(List.of(
                new Object[]{BRANCH, "USD", 2L}, new Object[]{OTHER, "VND", 1L}));
        review(() -> service.getBranchSettlement(caller, PERIOD));
    }

    @Test
    void branchUsesFrozenUsdAndNeverRecomputesEvidence() {
        var frozen = frozen("USD");
        when(periods.findByBranchIdAndPeriod(BRANCH, PERIOD)).thenReturn(Optional.of(frozen));
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("USD");
        assertThat(report.totalSellerGross()).isEqualByComparingTo("80");
        assertThat(report.totalCommission()).isEqualByComparingTo("5");
        assertThat(report.totalNetTransfer()).isEqualByComparingTo("75");
        assertThat(report.branches().getFirst().status()).isEqualTo(SettlementStatus.CLOSED);
        verifyNoInteractions(ledger);
    }

    @Test
    void rootIgnoresChangedLiveCurrencyForFrozenBranch() {
        actor(true);
        rootMoney();
        when(periods.findAllByRootIdAndPeriod(ROOT, PERIOD)).thenReturn(List.of(frozen("USD")));
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO)).thenReturn(List.of(
                new Object[]{BRANCH, null, 1L}, new Object[]{BRANCH, "VND", 1L},
                new Object[]{null, "USD", 1L}));
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("USD");
        assertThat(report.totalSellerGross()).isEqualByComparingTo("80");
        assertThat(report.totalNetTransfer()).isEqualByComparingTo("75");
    }

    @Test
    void rootRejectsFrozenCurrenciesThatCannotBeSummedTogether() {
        actor(true);
        var second = frozen("VND"); second.setBranchId(OTHER);
        when(partners.findAllById(any())).thenReturn(List.of(branch, partner(OTHER, ROOT)));
        when(periods.findAllByRootIdAndPeriod(ROOT, PERIOD)).thenReturn(List.of(frozen("USD"), second));
        review(() -> service.getBranchSettlement(caller, PERIOD));
    }

    @Test
    void rootRejectsFrozenCurrencyDifferentFromLiveBranch() {
        actor(true);
        when(partners.findAllById(any())).thenReturn(List.of(branch, partner(OTHER, ROOT)));
        when(periods.findAllByRootIdAndPeriod(ROOT, PERIOD)).thenReturn(List.of(frozen("USD")));
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{OTHER, "VND", 1L}));
        review(() -> service.getBranchSettlement(caller, PERIOD));
    }

    @Test
    void rootExcludesSelfOperatedZoneCurrencyWithItsMoney() {
        actor(true);
        rootMoney();
        var self = partner(OTHER, ROOT); self.setOperatedBy(OperatedBy.ROOT);
        when(partners.findAllById(any())).thenReturn(List.of(branch, self));
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO)).thenReturn(List.of(
                new Object[]{BRANCH, "USD", 2L}, new Object[]{OTHER, "VND", 1L}));
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("USD");
        assertThat(report.branches()).extracting(BranchSettlementRow::branchId).containsExactly(BRANCH);
        assertThat(report.totalNetTransfer()).isEqualByComparingTo("93");
    }

    @Test
    void closeStoresLedgerUsdAndKeepsSettlementAmounts() {
        actor(true);
        branchMoney("USD");
        rootMoney();
        when(ledger.settlementCurrencyGroupsComplex(ROOT, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{BRANCH, "USD", 2L}));
        service.closePeriod(caller, BRANCH, PERIOD);
        var capture = ArgumentCaptor.forClass(BranchSettlementPeriod.class);
        verify(periods).save(capture.capture());
        var saved = capture.getValue();
        assertThat(saved.getCurrency()).isEqualTo("USD");
        assertThat(saved.getSellerGross()).isEqualByComparingTo("100");
        assertThat(saved.getCommission()).isEqualByComparingTo("7");
        assertThat(saved.getHeldByRoot()).isEqualByComparingTo("100");
        assertThat(saved.getNetTransfer()).isEqualByComparingTo("93");
        assertThat(saved.getRootId()).isEqualTo(ROOT);
        assertThat(saved.getBranchId()).isEqualTo(BRANCH);
        assertThat(saved.getStatus()).isEqualTo(BranchSettlementPeriod.Status.CLOSED);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"VND"})
    void closeRejectsAmbiguousEvidenceWithoutSaving(String currency) {
        actor(true);
        when(ledger.currencyGroupsZone(BRANCH, FROM, TO)).thenReturn(List.of(
                new Object[]{"USD", 1L}, new Object[]{currency, 1L}));
        review(() -> service.closePeriod(caller, BRANCH, PERIOD));
        verify(periods, never()).save(any());
    }

    @Test
    void emptyOpenBranchUsesTenantCurrency() {
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("VND");
        assertThat(report.totalSellerGross()).isZero();
        assertThat(report.totalCommission()).isZero();
        assertThat(report.totalHeldByRoot()).isZero();
        assertThat(report.totalNetTransfer()).isZero();
    }

    @Test
    void emptyOpenRootUsesTenantCurrency() {
        actor(true);
        var report = service.getBranchSettlement(caller, PERIOD);
        assertThat(report.currencyCode()).isEqualTo("VND");
        assertThat(report.rootOwnGross()).isZero();
        assertThat(report.totalSellerGross()).isZero();
        assertThat(report.branches()).isEmpty();
    }

    @Test
    void closingEmptyPeriodPreservesConfiguredZeroSnapshot() {
        actor(true);
        service.closePeriod(caller, BRANCH, PERIOD);
        var capture = ArgumentCaptor.forClass(BranchSettlementPeriod.class);
        verify(periods).save(capture.capture());
        assertThat(capture.getValue().getCurrency()).isEqualTo("VND");
        assertThat(capture.getValue().getSellerGross()).isZero();
        assertThat(capture.getValue().getNetTransfer()).isZero();
    }

    @Test
    void entryPointsDeclareIndependentRepeatableReadSnapshot() throws Exception {
        var read = SettlementServiceImpl.class.getMethod("getBranchSettlement", User.class, String.class)
                .getAnnotation(Transactional.class);
        assertThat(read.readOnly()).isTrue();
        for (var method : List.of(
                SettlementServiceImpl.class.getMethod("getBranchSettlement", User.class, String.class),
                SettlementServiceImpl.class.getMethod("closePeriod", User.class, Integer.class, String.class),
                SettlementServiceImpl.class.getMethod("markSettled", User.class, Long.class, String.class))) {
            var tx = method.getAnnotation(Transactional.class);
            assertThat(tx.isolation()).as(method.getName()).isEqualTo(Isolation.REPEATABLE_READ);
            assertThat(tx.propagation()).as(method.getName()).isEqualTo(Propagation.REQUIRES_NEW);
            if (!method.getName().equals("getBranchSettlement")) assertThat(tx.readOnly()).isFalse();
        }
    }

    @Test
    void currencyReviewRetainsExactHttpError() {
        var error = new com.moovpark.moovparkbackend.exceptions.GlobalExceptionHandler()
                .handleBusinessException(new BusinessException("SETTLEMENT_CURRENCY_REVIEW_REQUIRED", "Reconcile currency evidence."));
        assertThat(error.getStatus()).isEqualTo(400);
        assertThat(error.getProperties()).containsEntry("errorCode", "SETTLEMENT_CURRENCY_REVIEW_REQUIRED");
    }

    private void branchMoney(String currency) {
        when(ledger.currencyGroupsZone(BRANCH, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{currency, 2L}));
        when(ledger.settlementForBranch(BRANCH, FROM, TO))
                .thenReturn(List.<Object[]>of(new Object[]{new BigDecimal("100"), new BigDecimal("7"), 2L}));
        when(ledger.custodyZone(eq(BRANCH), any(), any(), eq(FROM), eq(TO)))
                .thenReturn(List.<Object[]>of(new Object[]{ROOT, new BigDecimal("100")}));
    }

    private void rootMoney() {
        when(ledger.settlementByBranchComplex(ROOT, FROM, TO)).thenReturn(List.<Object[]>of(
                new Object[]{BRANCH, new BigDecimal("100"), new BigDecimal("7"), 2L}));
        when(ledger.custodyByBranchComplex(eq(ROOT), any(), any(), eq(FROM), eq(TO)))
                .thenReturn(List.<Object[]>of(new Object[]{BRANCH, ROOT, new BigDecimal("100")}));
    }

    private void actor(boolean isRoot) {
        when(contexts.resolve(caller)).thenReturn(new CallerContext(
                isRoot ? CallerContext.Persona.ROOT_OWNER : CallerContext.Persona.BRANCH_OWNER,
                isRoot ? ROOT : BRANCH, ROOT, isRoot, null, null, true,
                "node", "root", List.of(), null, null, List.of()));
    }

    private static Partner partner(int id, Integer parent) {
        var partner = Partner.builder().parentId(parent).country("VN").name("Node " + id)
                .type(parent == null ? PartnerType.COMPLEX : PartnerType.PARTNER)
                .operatedBy(parent == null ? OperatedBy.ROOT : OperatedBy.THIRD_PARTY)
                .commissionPercent(new BigDecimal("7")).build();
        partner.setId(id);
        return partner;
    }

    private static BranchSettlementPeriod frozen(String currency) {
        return BranchSettlementPeriod.builder().id(55L).rootId(ROOT).branchId(BRANCH).period(PERIOD)
                .currency(currency).sellerGross(new BigDecimal("80")).commission(new BigDecimal("5"))
                .heldByRoot(new BigDecimal("80")).netTransfer(new BigDecimal("75"))
                .direction(SettlementDirection.ROOT_PAYS_BRANCH)
                .status(BranchSettlementPeriod.Status.CLOSED).build();
    }

    private static void review(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
    }
}
