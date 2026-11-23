package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.*;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.executive.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExecutiveRevenueCurrencyTest {
    private static final LocalDate FROM = LocalDate.of(2026, 9, 1), TO = LocalDate.of(2026, 9, 30);
    private static final LocalDateTime START = FROM.atStartOfDay(), END = TO.plusDays(1).atStartOfDay().minusNanos(1);
    private final User caller = new User();
    private CallerContextService contexts;
    private PartnerRepository partners;
    private RevenueLedgerRepository revenue;
    private ReviewRepository reviews;
    private RegistrationRequestRepository registrations;
    private PayrollItemRepository payroll;
    private ExecutiveDashboardServiceImpl service;

    @BeforeEach
    void setup() {
        contexts = mock(CallerContextService.class); partners = mock(PartnerRepository.class);
        revenue = mock(RevenueLedgerRepository.class); reviews = mock(ReviewRepository.class);
        registrations = mock(RegistrationRequestRepository.class); payroll = mock(PayrollItemRepository.class);
        service = new ExecutiveDashboardServiceImpl(contexts, partners, new ExecutiveMatrixAssembler(),
                List.of(), new ExecutiveMetricRunner(), mock(KpiTargetRepository.class), revenue, reviews, registrations, payroll);
        actor(true);
        when(partners.findById(1)).thenReturn(Optional.of(partner(1, "HQ", PartnerType.CENTER)));
        when(partners.findAllById(any())).thenReturn(List.of(partner(2, "Alpha", PartnerType.PARTNER),
                partner(3, "Beta", PartnerType.PARTNER)));
    }

    @Test
    void usdEvidenceLabelsSignedMonthlyRevenueAndPreservesSeriesPayload() {
        knownUsd(List.of(3, 2));
        var row = amount(2, FROM, "60");
        when(revenue.revenueTrend(1, List.of(3, 2), START, END, "month"))
                .thenReturn(List.of(row));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", List.of(3, 2));
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.metric()).isEqualTo(MetricKey.REVENUE);
        assertThat(result.granularity()).isEqualTo("MONTH");
        assertThat(result.from()).isEqualTo(FROM); assertThat(result.to()).isEqualTo(TO);
        assertThat(result.series()).containsExactly(
                new TrendSeries(3, "Beta", List.of()),
                new TrendSeries(2, "Alpha", List.of(new TrendPoint(FROM, new BigDecimal("60")))));
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(3, 2), START, END);
    }

    @ParameterizedTest
    @CsvSource({"DAY,day,2026-09-10", "WEEK,week,2026-09-07", "MONTH,month,2026-09-01"})
    void requestedBucketsAndPointValuesStayUnchanged(String requested, String bucket, LocalDate day) {
        knownUsd(List.of(2));
        var row = amount(2, day, "60");
        when(revenue.revenueTrend(1, List.of(2), START, END, bucket)).thenReturn(List.of(row));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, requested, List.of(2));
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.granularity()).isEqualTo(requested);
        assertThat(result.series()).containsExactly(new TrendSeries(2, "Alpha", List.of(new TrendPoint(day, new BigDecimal("60")))));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"VND"})
    void mixedKnownOrNullEvidenceStopsBeforeRevenueAggregate(String currency) {
        when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), START, END))
                .thenReturn(List.of(new Object[]{"USD", 2L}, new Object[]{currency, 1L}));
        review(() -> service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", List.of(2)));
        verify(revenue, never()).revenueTrend(anyInt(), any(), any(), any(), any());
    }

    @Test
    void nullOnlyEvidenceCannotBeTreatedAsEmpty() {
        when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), START, END))
                .thenReturn(List.<Object[]>of(new Object[]{null, 1L}));
        review(() -> service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", List.of(2)));
        verify(revenue, never()).revenueTrend(anyInt(), any(), any(), any(), any());
    }

    @Test
    void emptyLedgerKeepsNamedEmptySeriesAndNoCurrency() {
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "DAY", List.of(3, 2));
        assertThat(result.currencyCode()).isNull();
        assertThat(result.series()).containsExactly(new TrendSeries(3, "Beta", List.of()), new TrendSeries(2, "Alpha", List.of()));
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(3, 2), START, END);
    }

    @Test
    void branchCallerCurrencyScopeContainsOnlyOwnBranch() {
        actor(false); knownUsd(List.of(2));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", null);
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.series()).containsExactly(new TrendSeries(2, "Alpha", List.of()));
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(2), START, END);
    }

    @Test
    void centerHeadquartersStaysOutsideOperationalBranchSelection() {
        knownUsd(List.of(2, 3));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", null);
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.series()).extracting(TrendSeries::branchId).containsExactly(2, 3);
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(2, 3), START, END);
    }

    @Test
    void complexVenueRootRemainsInDefaultCurrencyScope() {
        when(partners.findById(1)).thenReturn(Optional.of(partner(1, "Venue", PartnerType.COMPLEX)));
        knownUsd(List.of(1, 2, 3));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", null);
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.series()).extracting(TrendSeries::branchId).containsExactly(1, 2, 3);
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(1, 2, 3), START, END);
    }

    @Test
    void unselectedSiblingIsNotAddedToCurrencyQueryAndDuplicateIdsCollapse() {
        knownUsd(List.of(2));
        var result = service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", List.of(2, 2));
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.series()).extracting(TrendSeries::branchId).containsExactly(2);
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(2), START, END);
    }

    @Test
    void forbiddenBranchFailsBeforeAnyRevenueAccess() {
        assertThatThrownBy(() -> service.getTrend(caller, FROM, TO, MetricKey.REVENUE, "MONTH", List.of(2, 999)))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(revenue);
    }

    @Test
    void unsupportedMetricFailsBeforeScopeAndRevenueAccess() {
        assertThatThrownBy(() -> service.getTrend(caller, FROM, TO, MetricKey.CAPACITY, "MONTH", null))
                .isInstanceOf(BusinessException.class).hasMessage("Unsupported trend metric.");
        verifyNoInteractions(revenue, contexts);
    }

    @Test
    void satisfactionRetainsRatingBucketAndConfiguredCurrencyWithoutCurrencyGuard() {
        var row = mock(ReviewRepository.BranchTrendRow.class);
        when(row.getBranchId()).thenReturn(2); when(row.getBucket()).thenReturn(FROM); when(row.getValue()).thenReturn(4.5);
        when(reviews.ratingTrend(List.of(2), START, END, "day")).thenReturn(List.of(row));
        var result = service.getTrend(caller, FROM, TO, MetricKey.SATISFACTION, "DAY", List.of(2));
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.granularity()).isEqualTo("DAY");
        assertThat(result.series()).containsExactly(new TrendSeries(2, "Alpha", List.of(new TrendPoint(FROM, new BigDecimal("4.5")))));
        verifyNoInteractions(revenue);
    }

    @Test
    void enrollmentRetainsSignedCountAndConfiguredCurrencyWithoutCurrencyGuard() {
        var confirmed = mock(RegistrationRequestRepository.BranchTrendRow.class);
        when(confirmed.getBranchId()).thenReturn(2); when(confirmed.getBucket()).thenReturn(FROM); when(confirmed.getValue()).thenReturn(5L);
        var reversed = mock(RevenueLedgerRepository.BranchCountTrendRow.class);
        when(reversed.getBranchId()).thenReturn(2); when(reversed.getBucket()).thenReturn(FROM); when(reversed.getValue()).thenReturn(2L);
        when(registrations.confirmedTrend(List.of(2), START, END, "month")).thenReturn(List.of(confirmed));
        when(revenue.reversalTrend(1, List.of(2), START, END, "month")).thenReturn(List.of(reversed));
        var result = service.getTrend(caller, FROM, TO, MetricKey.ENROLLMENT_NET, "MONTH", List.of(2));
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.series()).containsExactly(new TrendSeries(2, "Alpha", List.of(new TrendPoint(FROM, new BigDecimal("3")))));
        verify(revenue, never()).currencyGroupsForExecutiveTrend(anyInt(), any(), any(), any());
    }

    @Test
    void payrollRatioRetainsMonthBucketsAndConfiguredCurrencyWhenSourcesAgree() {
        var revenueRow = amount(2, FROM, "200");
        when(revenue.revenueTrend(1, List.of(2), START, END, "month")).thenReturn(List.of(revenueRow));
        var cost = mock(PayrollItemRepository.BranchTrendRow.class);
        when(cost.getBranchId()).thenReturn(2); when(cost.getBucket()).thenReturn(FROM); when(cost.getValue()).thenReturn(new BigDecimal("50"));
        when(payroll.staffCostTrend(1, List.of(2), FROM, FROM)).thenReturn(List.of(cost));
        var result = service.getTrend(caller, FROM, TO, MetricKey.STAFF_COST_RATIO, "DAY", List.of(2));
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.granularity()).isEqualTo("MONTH");
        assertThat(result.series()).singleElement().satisfies(series ->
                assertThat(series.points()).singleElement().satisfies(point -> {
                    assertThat(point.bucket()).isEqualTo(FROM);
                    assertThat(point.value()).isEqualByComparingTo("25");
                }));
        verify(payroll).currencyGroupsForExecutiveCost(List.of(2), FROM, FROM);
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(2), START, END);
    }

    @ParameterizedTest
    @ValueSource(strings = {"payrollMixed", "payrollUnknown", "payrollOtherLabel", "revenueMixed", "revenueUnknown"})
    void payrollRatioStopsOnMixedUnknownOrDifferentlyLabeledSources(String scenario) {
        var vnd = new Object[]{"VND"}; var usd = new Object[]{"USD"}; var unknown = new Object[]{null};
        switch (scenario) {
            case "payrollMixed" -> when(payroll.currencyGroupsForExecutiveCost(List.of(2), FROM, FROM)).thenReturn(List.of(vnd, usd));
            case "payrollUnknown" -> when(payroll.currencyGroupsForExecutiveCost(List.of(2), FROM, FROM)).thenReturn(List.<Object[]>of(unknown));
            case "payrollOtherLabel" -> when(payroll.currencyGroupsForExecutiveCost(List.of(2), FROM, FROM)).thenReturn(List.<Object[]>of(usd));
            case "revenueMixed" -> when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), START, END)).thenReturn(List.of(vnd, usd));
            default -> when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), START, END)).thenReturn(List.<Object[]>of(unknown));
        }
        assertThatThrownBy(() -> service.getTrend(caller, FROM, TO, MetricKey.STAFF_COST_RATIO, "MONTH", List.of(2)))
                .isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo("EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED");
        verify(payroll, never()).staffCostTrend(anyInt(), any(), any(), any());
    }

    @Test
    void currencyReviewRetainsExactHttpStatusAndCode() {
        var result = new GlobalExceptionHandler().handleBusinessException(new BusinessException(
                "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED", "Reconcile evidence."));
        assertThat(result.getStatus()).isEqualTo(400);
        assertThat(result.getProperties()).containsEntry("errorCode", "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED");
    }

    @Test
    void trendDeclaresIndependentReadOnlyRepeatableReadSnapshot() throws Exception {
        var tx = ExecutiveDashboardServiceImpl.class.getMethod("getTrend", User.class, Integer.class, LocalDate.class, LocalDate.class,
                MetricKey.class, String.class, List.class, String.class).getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isTrue();
        assertThat(tx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(tx.isolation()).isEqualTo(Isolation.REPEATABLE_READ);
    }

    private void actor(boolean root) {
        when(contexts.resolve(caller)).thenReturn(new CallerContext(
                root ? CallerContext.Persona.ROOT_OWNER : CallerContext.Persona.BRANCH_OWNER,
                root ? 1 : 2, 1, root, null, null, true, "node", "root", root ? List.of(2, 3) : List.of(), null, null, List.of()));
    }

    private void knownUsd(List<Integer> ids) {
        when(revenue.currencyGroupsForExecutiveTrend(1, ids, START, END))
                .thenReturn(List.<Object[]>of(new Object[]{"USD", 2L}));
    }

    private static Partner partner(int id, String name, PartnerType type) {
        return Partner.builder().id(id).name(name).country("VN").type(type).build();
    }

    private static RevenueLedgerRepository.BranchTrendRow amount(int id, LocalDate day, String value) {
        var row = mock(RevenueLedgerRepository.BranchTrendRow.class);
        when(row.getBranchId()).thenReturn(id); when(row.getBucket()).thenReturn(day); when(row.getValue()).thenReturn(new BigDecimal(value));
        return row;
    }

    private static void review(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }
}
