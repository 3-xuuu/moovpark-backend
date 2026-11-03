package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.controllers.ExecutiveDashboardController;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.GlobalExceptionHandler;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.executive.*;
import com.moovpark.moovparkbackend.services.executive.metrics.RevenueMetricProvider;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExecutiveMatrixCurrencyTest {
    private static final LocalDate FROM = LocalDate.of(2026, 9, 1), TO = LocalDate.of(2026, 9, 30);
    private static final String ERROR = "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED";
    private static final ExecutiveScope SCOPE = ExecutiveScope.of(1, List.of(2), FROM, TO, "VND");
    private final User caller = new User();
    private RevenueLedgerRepository revenue;
    private RevenueMetricProvider provider;
    private ExecutiveMetricRunner runner;
    private ExecutiveDashboardServiceImpl service;
    private PdfRenderSupport pdf;
    private ExecutiveDashboardExportService exports;

    @BeforeEach
    void setup() {
        revenue = mock(RevenueLedgerRepository.class);
        provider = new RevenueMetricProvider(revenue);
        var contexts = mock(CallerContextService.class);
        when(contexts.resolve(any())).thenReturn(new CallerContext(CallerContext.Persona.ROOT_OWNER,
                1, 1, true, null, null, true, "HQ", "HQ", List.of(2), null, null, List.of()));
        var partners = mock(PartnerRepository.class);
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).name("HQ")
                .type(PartnerType.CENTER).country("VN").build()));
        when(partners.findAllById(List.of(2))).thenReturn(List.of(Partner.builder().id(2).name("Alpha")
                .type(PartnerType.PARTNER).country("VN").build()));
        runner = mock(ExecutiveMetricRunner.class);
        when(runner.runAsync(any(), any())).thenAnswer(call -> {
            var scope = (ExecutiveScope) call.getArgument(1);
            return CompletableFuture.supplyAsync(() -> Map.entry(MetricKey.REVENUE, provider.compute(scope)));
        });
        service = new ExecutiveDashboardServiceImpl(contexts, partners, new ExecutiveMatrixAssembler(),
                List.of(provider), runner, mock(KpiTargetRepository.class), revenue,
                mock(ReviewRepository.class), mock(RegistrationRequestRepository.class), mock(PayrollItemRepository.class));
        pdf = mock(PdfRenderSupport.class);
        exports = new ExecutiveDashboardExportService(service, pdf);
    }

    @Test
    void matchingEvidencePreservesSignedCurrentPreviousAndDelta() {
        known("VND"); amounts("60", "40");
        var result = provider.compute(SCOPE);
        assertThat(result).containsOnlyKeys(2);
        assertThat(result.get(2).value()).isEqualByComparingTo("60");
        assertThat(result.get(2).previousValue()).isEqualByComparingTo("40");
        assertThat(result.get(2).deltaPercent()).isEqualTo(50d);
        verify(revenue).currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to());
        verify(revenue).aggregateGrossByBranch(1, List.of(2), SCOPE.prevFrom(), SCOPE.from(), SCOPE.to(), SCOPE.prevTo());
    }

    @Test
    void matchingEvidencePreservesNegativeRevenue() {
        known("VND"); amounts("-20", "100");
        var result = provider.compute(SCOPE);
        assertThat(result.get(2).value()).isEqualByComparingTo("-20");
        assertThat(result.get(2).previousValue()).isEqualByComparingTo("100");
        assertThat(result.get(2).deltaPercent()).isEqualTo(-120d);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"USD"})
    void mixedEvidenceRejectsBeforeAggregate(String second) {
        when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to()))
                .thenReturn(List.of(new Object[]{"VND", 2L}, new Object[]{second, 1L}));
        review(() -> provider.compute(SCOPE));
        verify(revenue, never()).aggregateGrossByBranch(any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"USD"})
    void unknownOrMislabeledSingletonRejectsBeforeAggregate(String currency) {
        known(currency);
        review(() -> provider.compute(SCOPE));
        verify(revenue, never()).aggregateGrossByBranch(any(), any(), any(), any(), any(), any());
    }

    @Test
    void emptyEvidenceKeepsNamedMissingCellsAndConfiguredCurrency() {
        assertThat(provider.compute(SCOPE)).isEmpty();
        var result = service.getBranchMatrix(caller, FROM, TO, null, true);
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.rows()).singleElement().satisfies(row -> {
            assertThat(row.branchId()).isEqualTo(2);
            assertThat(row.branchName()).isEqualTo("Alpha");
            assertThat(row.metrics()).doesNotContainKey(MetricKey.REVENUE);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"matrix", "overview", "xlsx", "pdf"})
    void asyncCurrencyFailureMarksTheMetricWithoutBreakingConsumers(String consumer) {
        known(null);
        when(pdf.toPdf(anyString(), anyString(), any())).thenReturn(new byte[]{1});
        BranchMatrixResponse matrix = service.getBranchMatrix(caller, FROM, TO, null, true);
        assertThat(matrix.reviewRequired()).containsExactly(MetricKey.REVENUE);
        assertThat(matrix.columns()).isEmpty();
        switch (consumer) {
            case "matrix" -> assertThat(service.getBranchMatrix(caller, FROM, TO, null, true)
                    .reviewRequired()).containsExactly(MetricKey.REVENUE);
            case "overview" -> assertThat(service.getOverview(caller, FROM, TO).metrics()).isEmpty();
            case "xlsx" -> assertThat(exports.exportXlsx(caller, FROM, TO, null, true)).isNotEmpty();
            case "pdf" -> assertThat(exports.exportPdf(caller, FROM, TO, null, true)).containsExactly((byte) 1);
            default -> throw new AssertionError(consumer);
        }
    }

    @Test
    void matchingEvidenceKeepsMatrixOverviewAndXlsxValues() throws Exception {
        known("VND"); amounts("60", "40");
        BranchMatrixResponse matrix = service.getBranchMatrix(caller, FROM, TO, null, true);
        assertThat(matrix.currencyCode()).isEqualTo("VND");
        assertThat(matrix.rows()).singleElement().satisfies(row -> {
            assertThat(row.branchName()).isEqualTo("Alpha");
            assertThat(row.metrics().get(MetricKey.REVENUE).value()).isEqualByComparingTo("60");
            assertThat(row.metrics().get(MetricKey.REVENUE).previousValue()).isEqualByComparingTo("40");
        });
        var pulse = service.getOverview(caller, FROM, TO);
        assertThat(pulse.currencyCode()).isEqualTo("VND");
        assertThat(pulse.metrics()).singleElement().satisfies(metric -> {
            assertThat(metric.key()).isEqualTo(MetricKey.REVENUE);
            assertThat(metric.cell().value()).isEqualByComparingTo("60");
            assertThat(metric.cell().previousValue()).isEqualByComparingTo("40");
        });
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(exports.exportXlsx(caller, FROM, TO, null, true)))) {
            var sheet = workbook.getSheet("Branch Matrix");
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).contains("Currency: VND");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("Alpha");
            assertThat(sheet.getRow(5).getCell(1).getNumericCellValue()).isEqualTo(60d);
        }
    }

    @Test
    void unrelatedWorkerFailureKeepsCompletionExceptionAndCause() {
        var failure = new IllegalStateException("Database unavailable");
        when(runner.runAsync(any(), any())).thenReturn(CompletableFuture.failedFuture(failure));
        assertThatThrownBy(() -> service.getBranchMatrix(caller, FROM, TO, null, true))
                .isInstanceOf(CompletionException.class).hasCause(failure);
    }

    @ParameterizedTest
    @ValueSource(strings = {"branch-matrix", "overview", "branch-matrix.xlsx", "branch-matrix.pdf"})
    void httpMatrixKeepsRunningWhenOneMetricNeedsCurrencyReview(String route) throws Exception {
        known("USD");
        when(pdf.toPdf(anyString(), anyString(), any())).thenReturn(new byte[]{1});
        var mvc = MockMvcBuilders.standaloneSetup(new ExecutiveDashboardController(service, exports))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/api/executive/" + route).param("fromDate", FROM.toString()).param("toDate", TO.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void httpMatrixRetainsKnownCurrencyAndAmounts() throws Exception {
        known("VND"); amounts("60", "40");
        var mvc = MockMvcBuilders.standaloneSetup(new ExecutiveDashboardController(service, exports))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(get("/api/executive/branch-matrix").param("fromDate", FROM.toString()).param("toDate", TO.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("VND"))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(60))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.previousValue").value(40));
    }

    @Test
    void providerDeclaresIndependentReadOnlyRepeatableRead() throws Exception {
        var tx = RevenueMetricProvider.class.getMethod("compute", ExecutiveScope.class).getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isTrue();
        assertThat(tx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(tx.isolation()).isEqualTo(Isolation.REPEATABLE_READ);
    }

    private void known(String currency) {
        when(revenue.currencyGroupsForExecutiveTrend(1, List.of(2), SCOPE.prevFrom(), SCOPE.to()))
                .thenReturn(List.<Object[]>of(new Object[]{currency, 2L}));
    }

    private void amounts(String current, String previous) {
        var row = mock(RevenueLedgerRepository.BranchAmountRow.class);
        when(row.getBranchId()).thenReturn(2);
        when(row.getCurValue()).thenReturn(new BigDecimal(current));
        when(row.getPrevValue()).thenReturn(new BigDecimal(previous));
        when(revenue.aggregateGrossByBranch(1, List.of(2), SCOPE.prevFrom(), SCOPE.from(), SCOPE.to(), SCOPE.prevTo()))
                .thenReturn(List.of(row));
    }

    private static void review(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessException.class,
                error -> assertThat(error.getErrorCode()).isEqualTo(ERROR));
    }
}
