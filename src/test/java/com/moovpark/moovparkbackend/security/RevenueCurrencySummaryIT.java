package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RevenueCurrencySummaryIT extends RoleAuditTestSupport {
    @Autowired RevenueLedgerRepository revenue;

    private Partner root(String name) {
        var root = rootCenter(name); root.setCountry("VN"); return partnerRepository.save(root);
    }

    private void entry(Partner root, Partner branch, String currency, String amount) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId())
                .zoneId(branch == null ? null : branch.getId()).custodianNodeId(root.getId())
                .occurredAt(LocalDateTime.of(2026,9,10,12,0)).sourceType(RevenueSourceType.GUEST_ORDER).sourceRefId(1)
                .grossAmount(gross).complexNet(branch == null ? gross : BigDecimal.ZERO)
                .zoneNet(branch == null ? BigDecimal.ZERO : gross).currencyCode(currency).build());
    }

    private org.springframework.test.web.servlet.ResultActions summary(Partner partner) throws Exception {
        return mockMvc.perform(get("/api/partner/revenue/summary").param("from","2026-09-01")
                .param("to","2026-09-30").header("Authorization",bearer(ownerUserOf(partner))));
    }

    @Test void ownerSeesLedgerUsdEvenWhenCountryIsVn() throws Exception {
        var root = root("currency-known"); entry(root,null,"USD","100"); entry(root,null,"USD","-40");
        summary(root).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.grossTotal").value(60));
    }

    @Test void zeroUnknownRowRequiresReview() throws Exception {
        var root = root("currency-unknown"); entry(root,null,null,"0");
        summary(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test void netZeroMixedHistoryStillRequiresReview() throws Exception {
        var root = root("currency-mixed"); entry(root,null,"USD","100"); entry(root,null,"USD","-100");
        entry(root,null,"VND","0");
        summary(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test void branchDoesNotInheritAnotherBranchesCurrency() throws Exception {
        var root = root("currency-branches"); var usd = branchOf(root,"usd"); var vnd = branchOf(root,"vnd");
        entry(root,usd,"USD","100"); entry(root,vnd,"VND","500000");
        summary(usd).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.grossTotal").value(100));
        summary(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test void currencyParamViewsOneCurrencyOfAMixedPeriod() throws Exception {
        var root = root("currency-filter"); var usd = branchOf(root,"usd"); var vnd = branchOf(root,"vnd");
        entry(root,usd,"USD","100"); entry(root,vnd,"VND","500000"); entry(root,null,"VND","20000");
        mockMvc.perform(get("/api/partner/revenue/summary").param("from","2026-09-01").param("to","2026-09-30")
                .param("currency","VND").header("Authorization",bearer(ownerUserOf(root))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("VND"))
                .andExpect(jsonPath("$.grossTotal").value(520000));
        mockMvc.perform(get("/api/partner/revenue/summary").param("from","2026-09-01").param("to","2026-09-30")
                .param("currency","usd").header("Authorization",bearer(ownerUserOf(root))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.grossTotal").value(100));
    }

    @Test void currencyParamStillRefusesUnknownRows() throws Exception {
        var root = root("currency-filter-unknown"); entry(root,null,"VND","10"); entry(root,null,null,"0");
        mockMvc.perform(get("/api/partner/revenue/summary").param("from","2026-09-01").param("to","2026-09-30")
                .param("currency","VND").header("Authorization",bearer(ownerUserOf(root))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test void emptyPeriodStillReturnsZero() throws Exception {
        var root = root("currency-empty");
        summary(root).andExpect(status().isOk()).andExpect(jsonPath("$.grossTotal").value(0));
    }

    @Test void actualGroupingCountsNullAndKeepsBranchScope() {
        var root = root("currency-groups"); var usd = branchOf(root,"usd");
        entry(root,usd,"USD","100"); entry(root,null,null,"0");
        var from = LocalDateTime.of(2026,9,1,0,0); var to = LocalDateTime.of(2026,9,30,23,59,59);
        var groups = revenue.currencyGroupsComplex(root.getId(),from,to);
        assertThat(groups).hasSize(2);
        assertThat(groups.stream().filter(row -> row[0] == null).toList()).singleElement()
                .satisfies(row -> assertThat(((Number)row[1]).longValue()).isEqualTo(1));
        assertThat(revenue.currencyGroupsZone(usd.getId(),from,to)).singleElement().satisfies(row -> {
            assertThat(row[0]).isEqualTo("USD"); assertThat(((Number)row[1]).longValue()).isEqualTo(1);
        });
    }
}
