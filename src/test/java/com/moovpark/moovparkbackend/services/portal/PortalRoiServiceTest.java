package com.moovpark.moovparkbackend.services.portal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PortalRoiServiceTest {
    private final PortalRoiAssumptionRepository assumptions = mock(PortalRoiAssumptionRepository.class);
    private final PortalRoiScenarioRepository scenarios = mock(PortalRoiScenarioRepository.class);
    private final PortalRoiService service = new PortalRoiService(assumptions, scenarios, new ObjectMapper(), mock(PdfRenderSupport.class));

    @Test
    void licensingCalculationUsesVersionedServerAssumptions() {
        PortalRoiAssumptionSet set = PortalRoiAssumptionSet.builder()
                .id(7L).productLine("MOOVPARK_LICENSING").modelKey("STANDARD").country("*")
                .currency("USD").version(3).active(true)
                .configJson("""
                    {"exchangeRate":1.35,"licensingFee":10000,"setupFee":1000,"depositMonths":3,
                     "fitoutPerSqm":235,"utilitiesPerSqm":3,"royaltyRate":0.05,"saasFeeAnnual":1200,
                     "marketingRate":0.03,"cogsFnbRate":0.35,"defaultArea":300,"defaultRent":35,
                     "defaultAvgTicket":12,"defaultDailyVisitors":100,"defaultFnbConversionPct":50,
                     "defaultAvgFnbSpend":5,"defaultPayroll":3500,"defaultWorkingCapital":12000,
                     "defaultClassesRevenue":2500}
                    """).build();
        when(assumptions.findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(
                "MOOVPARK_LICENSING", "STANDARD", "VN")).thenReturn(Optional.empty());
        when(assumptions.findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(
                "MOOVPARK_LICENSING", "STANDARD", "*")).thenReturn(Optional.of(set));

        Investment investor = Investment.builder().id(12).productLine("MOOVPARK_LICENSING").country("VN").build();
        PortalRoiService.CalculationResponse result = service.calculate(investor,
                new PortalRoiService.CalculateRequest("standard", "base", null,
                        null, null, null, null, null, null, null, null, null, null, null, null));

        assertThat(result.assumptionSetId()).isEqualTo(7L);
        assertThat(result.assumptionVersion()).isEqualTo(3);
        assertThat(result.assumptionsApproved()).isFalse();
        assertThat(result.metrics().get("totalCapex")).isEqualByComparingTo(new BigDecimal("128850"));
        assertThat(result.metrics().get("monthlyRevenue")).isEqualByComparingTo(new BigDecimal("46000"));
        assertThat(result.metrics().get("monthlyOpex")).isEqualByComparingTo(new BigDecimal("20805"));
        assertThat(result.metrics().get("breakevenMonths")).isEqualByComparingTo(new BigDecimal("6"));
        assertThat(result.cumulativeCashFlow()).hasSize(61);
    }

    @Test
    void renderPdf_scenarioOfAnotherInvestor_isNotFoundNot500() {
        Investment other = new Investment();
        other.setId(2);
        when(scenarios.findByIdAndInvestmentId(4L, 2)).thenReturn(Optional.empty());

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.renderPdf(other, 4L, "en"))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
    }
}
