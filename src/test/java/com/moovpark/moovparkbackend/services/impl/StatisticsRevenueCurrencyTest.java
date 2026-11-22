package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.RevenueResponses.PartnerRevenueSummary;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator.FeeAccrual;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StatisticsRevenueCurrencyTest {
    @Mock PartnerRepository partnerRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock StudentRepository studentRepository;
    @Mock RevenueLedgerService revenueLedgerService;
    @Mock PlatformFeeCalculator platformFeeCalculator;
    @Mock StaffRepository staffRepository;
    @Mock MoovPassKeyRepository keyRepository;
    @InjectMocks StatisticsServiceImpl service;
    private final LocalDate from = LocalDate.of(2026, 9, 1), to = LocalDate.of(2026, 9, 30);

    private void root() {
        when(partnerRepository.findById(1)).thenReturn(Optional.of(Partner.builder().id(1)
                .type(PartnerType.CENTER).country("VN").build()));
    }

    @Test void dashboardUsesCheckedLedgerCurrency() {
        root();
        var summary = mock(PartnerRevenueSummary.class);
        when(summary.grossTotal()).thenReturn(new BigDecimal("60"));
        when(summary.currencyCode()).thenReturn("USD");
        when(revenueLedgerService.getSummaryForPartner(1, from, to)).thenReturn(summary);
        var result = service.getCenterDashboard(1, from, to);
        assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.totalRevenue()).isEqualByComparingTo("60");
    }

    @Test void dashboardDoesNotFallBackWhenSummaryNeedsReview() {
        root();
        var review = new BusinessException("REVENUE_CURRENCY_REVIEW_REQUIRED", "Currency evidence needs reconciliation.");
        when(revenueLedgerService.getSummaryForPartner(1, from, to)).thenThrow(review);
        when(revenueLedgerService.getSummaryForPartner(1, from, to, "VND")).thenThrow(review);
        assertThatThrownBy(() -> service.getCenterDashboard(1, from, to)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("REVENUE_CURRENCY_REVIEW_REQUIRED");
    }

    @Test void dashboardOfAMixedKnownCurrencyPeriodShowsTheTenantCurrency() {
        root();
        when(revenueLedgerService.getSummaryForPartner(1, from, to)).thenThrow(new BusinessException(
                "REVENUE_CURRENCY_REVIEW_REQUIRED", "Currency evidence needs reconciliation."));
        var summary = mock(PartnerRevenueSummary.class);
        when(summary.grossTotal()).thenReturn(new BigDecimal("700"));
        when(summary.currencyCode()).thenReturn("VND");
        when(revenueLedgerService.getSummaryForPartner(1, from, to, "VND")).thenReturn(summary);

        var result = service.getCenterDashboard(1, from, to);

        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.totalRevenue()).isEqualByComparingTo("700");
    }

    @Test void emptyDashboardRetainsConfiguredDisplayCurrency() {
        root();
        var summary = mock(PartnerRevenueSummary.class);
        when(summary.grossTotal()).thenReturn(BigDecimal.ZERO);
        when(revenueLedgerService.getSummaryForPartner(1, from, to)).thenReturn(summary);
        var result = service.getCenterDashboard(1, from, to);
        assertThat(result.currencyCode()).isEqualTo("VND");
        assertThat(result.totalRevenue()).isZero();
    }

    /**
     * Regression: a complex whose currency cannot be evidenced comes back from the calculator with
     * currency == null (reviewRequired). It used to reach sorted(...compareTo) and fail the whole
     * System Admin overview with a NullPointerException.
     */
    @Test void overviewSkipsAccrualsWithoutEvidencedCurrency() {
        var vnd = new FeeAccrual(from, "VND", 1, "A", "COMPLEX",
                new BigDecimal("100"), new BigDecimal("0.05"), new BigDecimal("5"), false);
        var unknown = vnd.markReviewRequired();
        when(platformFeeCalculator.computeAll(any(), any())).thenReturn(List.of(vnd, unknown));
        var result = service.getSystemOverviewStats();
        assertThat(result.systemRevenue()).hasSize(1);
        assertThat(result.systemRevenue().get(0).currencyCode()).isEqualTo("VND");
    }
    /** Talent Lite orgs are Partner rows (type CENTER) but must not inflate the System Admin center counts. */
    @Test void overviewExcludesTalentLiteOrgs() {
        var moovos = Partner.builder().id(1).type(PartnerType.CENTER).build();
        var lite = Partner.builder().id(2).type(PartnerType.CENTER).tenantKind(TenantKind.TALENT_LITE).build();
        when(partnerRepository.findAll()).thenReturn(List.of(moovos, lite));
        when(platformFeeCalculator.computeAll(any(), any())).thenReturn(List.of());
        assertThat(service.getSystemOverviewStats().totalCenters()).isEqualTo(1);
    }
}
