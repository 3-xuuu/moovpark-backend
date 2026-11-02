package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExecutiveRevenueCurrencyIT extends RoleAuditTestSupport {
    private static final LocalDateTime START = LocalDateTime.of(2026, 9, 1, 0, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 9, 30, 23, 59, 59, 999_999_000);
    @Autowired RevenueLedgerRepository revenue;

    private Partner root(String name) {
        var root = rootCenter(name);
        root.setCountry("VN");
        return partnerRepository.save(root);
    }

    private void entry(Partner root, Partner branch, String currency, String amount, LocalDateTime at) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId())
                .zoneId(branch == null ? null : branch.getId()).custodianNodeId(root.getId())
                .occurredAt(at).sourceType(RevenueSourceType.GUEST_ORDER).sourceRefId(1)
                .grossAmount(gross).complexNet(branch == null ? gross : BigDecimal.ZERO)
                .zoneNet(branch == null ? BigDecimal.ZERO : gross).currencyCode(currency).build());
    }

    private ResultActions trend(Partner caller, Integer branchId) throws Exception {
        return mockMvc.perform(get("/api/executive/trend").param("fromDate", "2026-09-01")
                .param("toDate", "2026-09-30").param("branchIds", branchId.toString())
                .header("Authorization", bearer(ownerUserOf(caller))));
    }

    @Test
    void selectedUsdSeriesKeepsSignedValuesDespiteVnCountryAndVndSibling() throws Exception {
        var root = root("executive-currency-known");
        var usd = branchOf(root, "usd"); var vnd = branchOf(root, "vnd");
        entry(root, usd, "USD", "100", START); entry(root, usd, "USD", "-40", END);
        entry(root, vnd, "VND", "500000", START); entry(root, null, null, "0", START);
        trend(root, usd.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.series[0].branchId").value(usd.getId()))
                .andExpect(jsonPath("$.series[0].points[0].value").value(60));
    }

    @Test
    void netZeroMixedHistoryRequiresExactHttpReviewError() throws Exception {
        var root = root("executive-currency-mixed"); var branch = branchOf(root, "mixed");
        entry(root, branch, "USD", "100", START); entry(root, branch, "USD", "-100", END);
        entry(root, branch, "VND", "0", START);
        trend(root, branch.getId()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test
    void zeroUnknownEvidenceRequiresReview() throws Exception {
        var root = root("executive-currency-unknown"); var branch = branchOf(root, "unknown");
        entry(root, branch, null, "0", START);
        trend(branch, branch.getId()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test
    void branchCallerCannotSelectSibling() throws Exception {
        var root = root("executive-currency-forbidden");
        var own = branchOf(root, "own"); var sibling = branchOf(root, "sibling");
        trend(own, sibling.getId()).andExpect(status().isForbidden());
    }

    @Test
    void emptyPeriodHasNoCurrencyAndRetainsNamedSeries() throws Exception {
        var root = root("executive-currency-empty"); var branch = branchOf(root, "empty");
        trend(root, branch.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").isEmpty())
                .andExpect(jsonPath("$.series[0].branchName").value(branch.getName()))
                .andExpect(jsonPath("$.series[0].points").isEmpty());
    }

    @Test
    void actualQueryKeepsSelectedScopeAndInclusiveBounds() {
        var root = root("executive-currency-query"); var branch = branchOf(root, "selected");
        var sibling = branchOf(root, "excluded"); var other = root("executive-other-root");
        entry(root, branch, "USD", "100", START); entry(root, branch, "USD", "-100", END);
        entry(root, branch, "VND", "0", START); entry(root, branch, null, "0", START);
        entry(root, sibling, "AUD", "99", START); entry(root, null, "SGD", "99", START);
        entry(other, null, "JPY", "99", START);
        entry(root, branch, "EUR", "99", START.minusNanos(1000));
        entry(root, branch, "GBP", "99", END.plusNanos(1000));
        var groups = revenue.currencyGroupsForExecutiveTrend(root.getId(), List.of(branch.getId()), START, END);
        assertThat(groups).hasSize(3);
        assertThat(groups.stream().filter(row -> "USD".equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat(((Number) row[1]).longValue()).isEqualTo(2));
        assertThat(groups.stream().filter(row -> "VND".equals(row[0])).toList()).singleElement()
                .satisfies(row -> assertThat(((Number) row[1]).longValue()).isEqualTo(1));
        assertThat(groups.stream().filter(row -> row[0] == null).toList()).singleElement()
                .satisfies(row -> assertThat(((Number) row[1]).longValue()).isEqualTo(1));
    }
}
