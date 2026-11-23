package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.controllers.PartnerSettlementController;
import com.moovpark.moovparkbackend.controllers.admin.AdminRoyaltyController;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.impl.SettlementServiceImpl;
import com.moovpark.moovparkbackend.services.royalty.impl.RoyaltyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RoyaltyCurrencyTest {
    private static final String PERIOD = "2026-09";
    private static final String ERROR = "ROYALTY_CURRENCY_REVIEW_REQUIRED";
    private PlatformFeeCalculator calculator;
    private RoyaltyPeriodRepository periods;
    private RoyaltyAdjustmentRepository adjustments;
    private PartnerRepository partners;
    private com.moovpark.moovparkbackend.services.affiliate.AffiliateService affiliates;
    private RoyaltyServiceImpl royalty;
    private SettlementServiceImpl settlements;
    private PlatformFeeRuleRepository rates;
    private RoyaltyPeriod draft;

    @BeforeEach
    void setup() {
        calculator = mock(PlatformFeeCalculator.class);
        periods = mock(RoyaltyPeriodRepository.class);
        adjustments = mock(RoyaltyAdjustmentRepository.class);
        partners = mock(PartnerRepository.class);
        affiliates = mock(com.moovpark.moovparkbackend.services.affiliate.AffiliateService.class);
        rates = mock(PlatformFeeRuleRepository.class);
        royalty = new RoyaltyServiceImpl(rates, periods, adjustments, partners, affiliates, calculator);
        var contexts = mock(CallerContextService.class);
        when(contexts.resolve(any())).thenReturn(new CallerContext(CallerContext.Persona.ROOT_OWNER,
                1, 1, true, null, null, true, "HQ", "HQ", List.of(2), null, null, List.of()));
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).type(PartnerType.COMPLEX)
                .country("VN").name("HQ").build()));
        settlements = new SettlementServiceImpl(contexts, mock(RevenueLedgerRepository.class),
                mock(BranchSettlementPeriodRepository.class), partners, periods, royalty, calculator,
                new OperatingUnitService(partners));
        draft = RoyaltyPeriod.builder().id(7L).partnerId(1).period(PERIOD).currency("VND").build();
        when(periods.findById(7L)).thenReturn(Optional.of(draft));
        when(periods.save(any())).thenAnswer(call -> {
            RoyaltyPeriod row = call.getArgument(0); if (row.getId() == null) row.setId(7L); return row;
        });
    }

    @Test
    void estimateKeepsUsdAndSignedBaseWithoutCreatingPeriod() {
        evidence(accrual("USD", "100"), accrual("USD", "-40"));
        var result = settlements.getRoyaltySettlement(new User(), PERIOD).current();
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.grossSnapshot()).isEqualByComparingTo("60");
        assertThat(result.feeAmount()).isEqualByComparingTo("3");
        assertThat(result.status()).isEqualTo("ESTIMATED");
        verify(periods, never()).save(any());
        verify(calculator).computeForPartner(1, LocalDateTime.of(2026, 9, 1, 0, 0),
                LocalDateTime.of(2026, 10, 1, 0, 0));
    }

    @Test
    void emptyEstimateHasNoCurrencyAndZeroMoney() {
        var result = settlements.getRoyaltySettlement(new User(), PERIOD).current();
        assertThat(result.currencyCode()).isNull();
        assertThat(result.grossSnapshot()).isZero();
        assertThat(result.feeAmount()).isZero();
        verify(periods, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "VND"})
    void mixedOrUnknownEvidenceRejectsEstimateAndDraftRefresh(String currency) {
        evidence(accrual("USD", "100"), accrual("USD", "-100"), accrual(currency, "0"));
        review(() -> settlements.getRoyaltySettlement(new User(), PERIOD));
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(draft));
        review(() -> royalty.getOrRefreshDraft(1, PERIOD));
        verify(periods, never()).save(any());
        assertThat(draft.getCurrency()).isEqualTo("VND");
        assertThat(draft.getGrossSnapshot()).isZero();
    }

    @Test
    void newDraftAdoptsUsdInsteadOfCountryCurrency() {
        evidence(accrual("USD", "100"), accrual("USD", "-40"));
        var result = royalty.getOrRefreshDraft(1, PERIOD);
        assertThat(result.getCurrency()).isEqualTo("USD");
        assertThat(result.getGrossSnapshot()).isEqualTo(60L);
        assertThat(result.getFeeAmount()).isEqualTo(3L);
        assertThat(result.getFeeRateSnapshot()).isEqualByComparingTo("5");
        assertThat(result.getStatus()).isEqualTo(RoyaltyPeriodStatus.DRAFT);
    }

    @Test
    void unadjustedDraftRefreshAndCloseKeepExistingIntegerFormula() {
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(draft));
        evidence(accrual("USD", "100.6"));
        var refreshed = royalty.getOrRefreshDraft(1, PERIOD);
        assertThat(refreshed.getCurrency()).isEqualTo("USD");
        assertThat(refreshed.getGrossSnapshot()).isEqualTo(101L);
        assertThat(refreshed.getFeeAmount()).isEqualTo(5L);
        var closed = royalty.closePeriod(7L, 8);
        assertThat(closed.getCurrency()).isEqualTo("USD");
        assertThat(closed.getStatus()).isEqualTo(RoyaltyPeriodStatus.CLOSED);
        assertThat(closed.getClosedByUserId()).isEqualTo(8);
        assertThat(closed.getClosedAt()).isNotNull();
    }

    @Test
    void zeroSumAdjustmentsStillBindTheStoredCurrency() {
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(draft));
        when(adjustments.findAllByPeriodIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(
                adjustment(10), adjustment(-10)));
        evidence(accrual("USD", "100"));
        review(() -> royalty.getOrRefreshDraft(1, PERIOD));
        review(() -> royalty.closePeriod(7L, 8));
        assertThat(draft.getCurrency()).isEqualTo("VND");
        assertThat(draft.getStatus()).isEqualTo(RoyaltyPeriodStatus.DRAFT);
        verify(periods, never()).save(any());
    }

    @Test
    void matchingAdjustmentAndNegativeBaseKeepExistingFeeClamp() {
        draft.setCurrency("USD");
        when(adjustments.findAllByPeriodIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(adjustment(20)));
        evidence(accrual("USD", "-100"));
        var result = royalty.closePeriod(7L, 8);
        assertThat(result.getGrossSnapshot()).isEqualTo(-100L);
        assertThat(result.getAdjustmentTotal()).isEqualTo(20L);
        assertThat(result.getFeeAmount()).isZero();
        assertThat(result.getCurrency()).isEqualTo("USD");
    }

    @Test
    void emptyDraftRetainsStoredCurrencyAndAdjustmentUnit() {
        draft.setCurrency("SGD");
        when(adjustments.findAllByPeriodIdOrderByCreatedAtDesc(7L)).thenReturn(List.of(adjustment(100)));
        var result = royalty.closePeriod(7L, 8);
        assertThat(result.getCurrency()).isEqualTo("SGD");
        assertThat(result.getGrossSnapshot()).isZero();
        assertThat(result.getAdjustmentTotal()).isEqualTo(100L);
        assertThat(result.getFeeAmount()).isEqualTo(5L);
    }

    @Test
    void unknownEvidencePreventsCloseAndAdjustmentCompletion() {
        evidence(accrual(null, "0"));
        review(() -> royalty.closePeriod(7L, 8));
        review(() -> royalty.addAdjustment(7L, 10, "correction", 8));
        assertThat(draft.getStatus()).isEqualTo(RoyaltyPeriodStatus.DRAFT);
        verify(periods, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = RoyaltyPeriodStatus.class, names = {"CLOSED", "COLLECTED"})
    void frozenPeriodsKeepSnapshotWithoutReadingLiveSources(RoyaltyPeriodStatus status) {
        draft.setStatus(status); draft.setCurrency("SGD"); draft.setGrossSnapshot(120L); draft.setFeeAmount(6L);
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(draft));
        when(periods.findAllByPartnerIdOrderByPeriodDesc(1)).thenReturn(List.of(draft));
        var report = settlements.getRoyaltySettlement(new User(), PERIOD);
        assertThat(report.current().currencyCode()).isEqualTo("SGD");
        assertThat(report.current().grossSnapshot()).isEqualByComparingTo("120");
        assertThat(report.current().feeAmount()).isEqualByComparingTo("6");
        assertThat(report.history()).singleElement().isEqualTo(report.current());
        assertThat(royalty.getOrRefreshDraft(1, PERIOD)).isSameAs(draft);
        verifyNoInteractions(calculator);
    }

    @Test
    void collectionPreservesSnapshotAndAffiliateAccrual() {
        draft.setStatus(RoyaltyPeriodStatus.CLOSED); draft.setCurrency("USD"); draft.setGrossSnapshot(100L);
        draft.setFeeAmount(5L);
        var result = royalty.markCollected(7L, "proof");
        assertThat(result.getCurrency()).isEqualTo("USD");
        assertThat(result.getGrossSnapshot()).isEqualTo(100L);
        assertThat(result.getFeeAmount()).isEqualTo(5L);
        assertThat(result.getStatus()).isEqualTo(RoyaltyPeriodStatus.COLLECTED);
        assertThat(result.getProofUrl()).isEqualTo("proof");
        verify(affiliates).accrueRoyalty(result);
        verifyNoInteractions(calculator);
    }

    @Test
    void httpEstimateReturnsUsdAndCurrencyErrorsReturnExact400() throws Exception {
        var http = MockMvcBuilders.standaloneSetup(new PartnerSettlementController(settlements))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        evidence(accrual("USD", "100"));
        http.perform(get("/api/partner/settlements/royalty").param("period", PERIOD))
                .andExpect(status().isOk()).andExpect(jsonPath("$.current.currencyCode").value("USD"))
                .andExpect(jsonPath("$.current.grossSnapshot").value(100))
                .andExpect(jsonPath("$.current.feeAmount").value(5));
        evidence(accrual(null, "0"));
        http.perform(get("/api/partner/settlements/royalty").param("period", PERIOD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(ERROR));
    }

    @Test
    void httpRefreshAdjustmentAndCloseReturnExactCurrencyError() throws Exception {
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(draft));
        evidence(accrual(null, "0"));
        var http = MockMvcBuilders.standaloneSetup(new AdminRoyaltyController(rates, periods, adjustments, royalty, partners))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        http.perform(post("/api/admin/royalty/periods/7/refresh"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(ERROR));
        http.perform(post("/api/admin/royalty/periods/7/close"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(ERROR));
        http.perform(post("/api/admin/royalty/periods/7/adjustments").contentType("application/json")
                        .content("{\"amount\":10,\"reason\":\"correction\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(ERROR));
    }

    private RoyaltyPeriod closedFlagged(long fee) {
        RoyaltyPeriod closed = RoyaltyPeriod.builder().id(7L).partnerId(1).period(PERIOD).currency("VND")
                .status(RoyaltyPeriodStatus.CLOSED).reviewRequired(true).feeAmount(fee).grossSnapshot(1000L).build();
        when(periods.findByPartnerIdAndPeriod(1, PERIOD)).thenReturn(Optional.of(closed));
        return closed;
    }

    @Test
    void refreshClearsStaleReviewFlagOnClosedPeriodWithoutChangingMoney() {
        var closed = closedFlagged(321_000L);
        evidence(accrual("VND", "100"));
        var row = royalty.getOrRefreshDraft(1, PERIOD);
        assertThat(row.isReviewRequired()).isFalse();
        assertThat(row.getFeeAmount()).isEqualTo(321_000L);
        assertThat(row.getGrossSnapshot()).isEqualTo(1000L);
        assertThat(row.getStatus()).isEqualTo(RoyaltyPeriodStatus.CLOSED);
        assertThat(closed.getCurrency()).isEqualTo("VND");
    }

    @Test
    void refreshKeepsReviewFlagWhenSourcesStillNeedReview() {
        closedFlagged(321_000L);
        evidence(accrual("VND", "100").markReviewRequired());
        assertThat(royalty.getOrRefreshDraft(1, PERIOD).isReviewRequired()).isTrue();
    }

    @Test
    void refreshKeepsReviewFlagWhenEvidencedCurrencyDiffersFromSnapshot() {
        closedFlagged(321_000L);
        evidence(accrual("USD", "100"));
        assertThat(royalty.getOrRefreshDraft(1, PERIOD).isReviewRequired()).isTrue();
    }

    private void evidence(PlatformFeeCalculator.FeeAccrual... rows) {
        when(calculator.computeForPartner(eq(1), any(), any())).thenReturn(List.of(rows));
    }

    private PlatformFeeCalculator.FeeAccrual accrual(String currency, String amount) {
        var base = new BigDecimal(amount); var rate = new BigDecimal("0.05");
        return new PlatformFeeCalculator.FeeAccrual(LocalDate.of(2026, 9, 10), currency,
                1, "HQ", "COMPLEX", base, rate, base.multiply(rate), false);
    }

    private RoyaltyAdjustment adjustment(long amount) {
        return RoyaltyAdjustment.builder().periodId(7L).amount(amount).build();
    }

    private void review(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ERROR));
    }
}
