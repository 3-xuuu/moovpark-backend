package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.dto.response.RevenueResponses.*;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RevenueCurrencySummaryTest {
    private final RevenueLedgerRepository ledger = mock(RevenueLedgerRepository.class);
    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final RoyaltyService royalty = mock(RoyaltyService.class);
    private final RevenueLedgerServiceImpl service = new RevenueLedgerServiceImpl(royalty, ledger,
            mock(SessionLedgerRepository.class), partners, mock(TuitionCreditEntryRepository.class));
    private final LocalDate from = LocalDate.of(2026, 9, 1), to = LocalDate.of(2026, 9, 30);
    private final LocalDateTime start = from.atStartOfDay(), end = to.atTime(LocalTime.MAX);

    private void scope(boolean branch, List<Object[]> groups) {
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2).country("VN")
                .type(branch ? PartnerType.PARTNER : PartnerType.CENTER).parentId(branch ? 1 : null).build()));
        if (branch) when(ledger.currencyGroupsZone(2, start, end)).thenReturn(groups);
        else when(ledger.currencyGroupsComplex(2, start, end)).thenReturn(groups);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void oneKnownCurrencyLabelsSignedTotalsDespiteDifferentCountry(boolean branch) {
        scope(branch, List.<Object[]>of(new Object[]{"USD", 2L}));
        var breakdown = List.of(new Object[]{RevenueSourceType.REGISTRATION_FEE, new BigDecimal("100"), new BigDecimal("20"), 1L},
                new Object[]{RevenueSourceType.REGISTRATION_REVERSAL, new BigDecimal("-40"), new BigDecimal("-8"), 1L});
        var trend = List.of(new Object[]{java.sql.Date.valueOf(from), new BigDecimal("20"), new BigDecimal("100")},
                new Object[]{java.sql.Date.valueOf(to), new BigDecimal("-8"), new BigDecimal("-40")});
        if (branch) {
            when(ledger.breakdownZone(2, start, end)).thenReturn(breakdown);
            when(ledger.dailyTrendZone(2, start, end)).thenReturn(trend);
            when(ledger.custodyZone(eq(2),any(),any(),eq(start),eq(end))).thenReturn(List.of(
                    new Object[]{2,new BigDecimal("20")}, new Object[]{1,new BigDecimal("70")}, new Object[]{null,new BigDecimal("10")}));
        } else {
            when(ledger.breakdownComplex(2, start, end)).thenReturn(breakdown);
            when(ledger.dailyTrendComplex(2, start, end)).thenReturn(trend);
            when(ledger.custodyByBranchComplex(eq(2),any(),any(),eq(start),eq(end))).thenReturn(List.of(
                    new Object[]{3,3,new BigDecimal("20")}, new Object[]{3,2,new BigDecimal("70")},
                    new Object[]{3,null,new BigDecimal("10")}));
            when(ledger.partnerBreakdownComplex(2,start,end))
                    .thenReturn(List.<Object[]>of(new Object[]{3,new BigDecimal("60"),2L}));
            when(partners.findAllById(any())).thenReturn(List.of(Partner.builder().id(3).name("Branch")
                    .parentId(2).type(PartnerType.PARTNER).operatedBy(OperatedBy.THIRD_PARTY).build()));
        }

        var result = service.getSummaryForPartner(2, from, to);

        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.grossTotal()).isEqualByComparingTo("60");
        assertThat(result.netTotal()).isEqualByComparingTo("12");
        assertThat(result.scope()).isEqualTo(branch ? "ZONE" : "COMPLEX");
        assertThat(result.breakdown()).hasSize(2);
        assertThat(result.breakdown()).containsExactly(
                new SourceBreakdown("REGISTRATION_FEE",new BigDecimal("100"),new BigDecimal("20"),1),
                new SourceBreakdown("REGISTRATION_REVERSAL",new BigDecimal("-40"),new BigDecimal("-8"),1));
        assertThat(result.dailyTrend()).containsExactly(
                new DailyPoint(from,new BigDecimal("20"),new BigDecimal("100")),
                new DailyPoint(to,new BigDecimal("-8"),new BigDecimal("-40")));
        assertThat(result.platformFeeRate()).isZero();
        assertThat(result.platformFee()).isZero();
        assertThat(result.netAfterPlatformFee()).isEqualByComparingTo("60");
        assertThat(result.custody()).singleElement().satisfies(row -> {
            assertThat(row.branchId()).isEqualTo(branch ? 2 : 3);
            assertThat(row.branchName()).isEqualTo(branch ? null : "Branch");
            assertThat(row.collected()).isEqualByComparingTo("100");
            assertThat(row.heldByBranch()).isEqualByComparingTo("20");
            assertThat(row.heldByRoot()).isEqualByComparingTo("70");
            assertThat(row.unknown()).isEqualByComparingTo("10");
        });
        if (branch) assertThat(result.partnerBreakdown()).isEmpty();
        else assertThat(result.partnerBreakdown()).containsExactly(new PartnerBreakdown(3,"Branch",false,new BigDecimal("60"),2,100.0));
        assertThat(result.rootOwnSales()).isEmpty();
        if (branch) verify(ledger, never()).currencyGroupsComplex(any(), any(), any());
        else verify(ledger, never()).currencyGroupsZone(any(), any(), any());
    }

    @Test void complexPlatformFeeKeepsItsExistingRateAndArithmetic() {
        scope(false, List.<Object[]>of(new Object[]{"USD",2L}));
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2)
                .type(PartnerType.COMPLEX).country("VN").build()));
        when(ledger.breakdownComplex(2,start,end)).thenReturn(List.<Object[]>of(new Object[]{
                RevenueSourceType.REGISTRATION_FEE,new BigDecimal("60"),new BigDecimal("12"),2L}));
        when(royalty.resolveFeeRate(eq(2),any())).thenReturn(new BigDecimal("5"));

        var result = service.getSummaryForPartner(2,from,to);

        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.grossTotal()).isEqualByComparingTo("60");
        assertThat(result.netTotal()).isEqualByComparingTo("12");
        assertThat(result.platformFeeRate()).isEqualByComparingTo("0.05");
        assertThat(result.platformFee()).isEqualByComparingTo("3");
        assertThat(result.netAfterPlatformFee()).isEqualByComparingTo("57");
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void emptyPeriodUsesTenantCurrency(boolean branch) {
        scope(branch, List.of());
        var result = service.getSummaryForPartner(2, from, to);
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.grossTotal()).isZero();
        assertThat(result.netTotal()).isZero();
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void mixedPeriodCannotReachMonetaryQueries(boolean branch) {
        scope(branch, List.of(new Object[]{"USD", 1L}, new Object[]{"VND", 1L}));
        rejectedBeforeSums(branch);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void unknownCurrencyCannotReachMonetaryQueries(boolean branch) {
        scope(branch, List.<Object[]>of(new Object[]{null, 1L}));
        rejectedBeforeSums(branch);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void knownAndUnknownRowsCannotBeRelabelledAsKnown(boolean branch) {
        scope(branch, List.of(new Object[]{"USD", 1L}, new Object[]{null, 1L}));
        rejectedBeforeSums(branch);
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void currencyFilterViewsOneKnownCurrencyOfAMixedPeriod(boolean branch) {
        scope(branch, List.of(new Object[]{"USD", 2L}, new Object[]{"VND", 5L}));
        var breakdown = List.<Object[]>of(new Object[]{RevenueSourceType.REGISTRATION_FEE, new BigDecimal("700"), new BigDecimal("700"), 5L});
        if (branch) when(ledger.breakdownZone(2, start, end, "VND")).thenReturn(breakdown);
        else when(ledger.breakdownComplex(2, start, end, "VND")).thenReturn(breakdown);

        var result = service.getSummaryForPartner(2, from, to, "vnd");

        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.grossTotal()).isEqualByComparingTo("700");
        if (branch) verify(ledger).dailyTrendZone(2, start, end, "VND");
        else verify(ledger).dailyTrendComplex(2, start, end, "VND");
    }

    @Test void currencyFilterWithNoRowsInThatCurrencyIsAnEmptyViewInThatCurrency() {
        scope(false, List.<Object[]>of(new Object[]{"VND", 5L}));

        var result = service.getSummaryForPartner(2, from, to, "USD");

        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.grossTotal()).isZero();
    }

    @Test void currencyFilterNeverHidesUnknownCurrencyRows() {
        scope(false, List.of(new Object[]{"VND", 5L}, new Object[]{null, 1L}));

        assertThatThrownBy(() -> service.getSummaryForPartner(2, from, to, "VND")).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("REVENUE_CURRENCY_REVIEW_REQUIRED");
    }

    @Test void malformedCurrencyFilterIsRejected() {
        assertThatThrownBy(() -> service.getSummaryForPartner(2, from, to, "DONG")).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("REVENUE_CURRENCY_INVALID");
    }

    private void rejectedBeforeSums(boolean branch) {
        assertThatThrownBy(() -> service.getSummaryForPartner(2, from, to)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("REVENUE_CURRENCY_REVIEW_REQUIRED");
        if (branch) verify(ledger).currencyGroupsZone(2, start, end);
        else verify(ledger).currencyGroupsComplex(2, start, end);
        verifyNoMoreInteractions(ledger);
    }

    @Test void reviewErrorRetainsHttp400AndExactCode() {
        var problem = new GlobalExceptionHandler().handleBusinessException(new BusinessException(
                "REVENUE_CURRENCY_REVIEW_REQUIRED", "Currency evidence needs reconciliation."));
        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getProperties()).containsEntry("errorCode", "REVENUE_CURRENCY_REVIEW_REQUIRED");
    }

    @Test void summaryDeclaresAnIndependentReadOnlyRepeatableSnapshot() throws Exception {
        var contract = RevenueLedgerServiceImpl.class.getMethod("getSummaryForPartner",
                Integer.class, LocalDate.class, LocalDate.class).getAnnotation(Transactional.class);
        assertThat(contract.readOnly()).isTrue();
        assertThat(contract.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(contract.isolation()).isEqualTo(Isolation.REPEATABLE_READ);
    }
}
