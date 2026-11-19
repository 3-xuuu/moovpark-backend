package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.dto.response.SettlementResponses.SettlementDirection;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SettlementCurrencyIT extends RoleAuditTestSupport {
    @Autowired RevenueLedgerRepository revenue;
    @Autowired BranchSettlementPeriodRepository settlements;
    private static final String ROUTE = "/api/partner/settlements";
    private static final String PERIOD = "2026-09";

    @Test
    void branchAndRootUseUsdOnVnPartnerAndCloseKeepsUsd() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-usd");
        entry(root, branch, "USD", "100");
        read(branch).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.totalSellerGross").value(100));
        read(root).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"));
        close(root, branch).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"));
        var frozen = settlements.findByBranchIdAndPeriod(branch.getId(), PERIOD).orElseThrow();
        assertThat(frozen.getCurrency()).isEqualTo("USD");
        assertThat(frozen.getSellerGross()).isEqualByComparingTo("100");
    }

    @Test
    void unknownZeroRowRejectsReadAndCloseWithoutSnapshot() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-null");
        entry(root, branch, null, "0");
        read(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        read(branch).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        close(root, branch).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        assertThat(settlements.findByBranchIdAndPeriod(branch.getId(), PERIOD)).isEmpty();
    }

    @Test
    void netZeroMixedHistoryCannotBypassReview() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-mixed");
        entry(root, branch, "USD", "100"); entry(root, branch, "USD", "-100");
        entry(root, branch, "VND", "0");
        read(branch).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        read(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test
    void oneBranchDoesNotInheritSiblingCurrency() throws Exception {
        var root = root(); var usd = branchOf(root, "settlement-usd-scope");
        var vnd = branchOf(root, "settlement-vnd-scope");
        entry(root, usd, "USD", "100"); entry(root, vnd, "VND", "100000");
        read(usd).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.totalSellerGross").value(100));
        read(root).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test
    void frozenSnapshotRetainsUsdDespiteNewUnknownHistory() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-frozen");
        frozen(root, branch);
        entry(root, branch, null, "999");
        read(branch).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.totalSellerGross").value(80))
                .andExpect(jsonPath("$.totalNetTransfer").value(75));
        read(root).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.totalSellerGross").value(80));
    }

    @Test
    void rootReportCurrencyFailureRollsBackClose() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-rollback");
        entry(root, branch, "USD", "100"); entry(root, null, "VND", "100000");
        close(root, branch).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        assertThat(settlements.findByBranchIdAndPeriod(branch.getId(), PERIOD)).isEmpty();
    }

    @Test
    void rootReportCurrencyFailureRollsBackMarkSettled() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-mark-rollback");
        var frozen = frozen(root, branch);
        entry(root, null, "VND", "100000");
        mockMvc.perform(post(ROUTE + "/" + frozen.getId() + "/settle")
                        .header("Authorization", bearer(ownerUserOf(root))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SETTLEMENT_CURRENCY_REVIEW_REQUIRED"));
        var saved = settlements.findById(frozen.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(BranchSettlementPeriod.Status.CLOSED);
        assertThat(saved.getSettledAt()).isNull();
        assertThat(saved.getCurrency()).isEqualTo("USD");
        assertThat(saved.getNetTransfer()).isEqualByComparingTo("75");
    }

    @Test
    void emptyReadUsesTenantCurrencyAndEmptyCloseStillWorks() throws Exception {
        var root = root(); var branch = branchOf(root, "settlement-empty");
        read(root).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("VND"))
                .andExpect(jsonPath("$.totalSellerGross").value(0));
        read(branch).andExpect(status().isOk()).andExpect(jsonPath("$.currencyCode").value("VND"));
        close(root, branch).andExpect(status().isOk());
        assertThat(settlements.findByBranchIdAndPeriod(branch.getId(), PERIOD).orElseThrow().getCurrency())
                .isEqualTo("VND");
    }

    @Test
    void actualJpaGroupsRetainZoneNullAndRootOwnEvidence() {
        var root = root(); var branch = branchOf(root, "settlement-groups");
        entry(root, branch, "USD", "100"); entry(root, branch, "USD", "-100");
        entry(root, null, null, "0");
        var groups = revenue.settlementCurrencyGroupsComplex(root.getId(),
                LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 23, 59, 59));
        assertThat(groups).hasSize(2);
        assertThat(groups.stream().filter(row -> row[0] == null).toList()).singleElement().satisfies(row -> {
            assertThat(row[1]).isNull(); assertThat(((Number) row[2]).longValue()).isEqualTo(1);
        });
        assertThat(groups.stream().filter(row -> branch.getId().equals(row[0])).toList())
                .singleElement().satisfies(row -> {
                    assertThat(row[1]).isEqualTo("USD"); assertThat(((Number) row[2]).longValue()).isEqualTo(2);
                });
    }

    private Partner root() {
        var root = rootCenter("settlement-currency"); root.setCountry("VN"); return partnerRepository.save(root);
    }

    private void entry(Partner root, Partner branch, String currency, String amount) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId())
                .zoneId(branch == null ? null : branch.getId()).custodianNodeId(root.getId())
                .occurredAt(LocalDateTime.of(2026, 9, 10, 12, 0)).sourceType(RevenueSourceType.GUEST_ORDER)
                .sourceRefId(1).grossAmount(gross).complexNet(BigDecimal.ZERO).zoneNet(gross)
                .currencyCode(currency).build());
    }

    private BranchSettlementPeriod frozen(Partner root, Partner branch) {
        return settlements.saveAndFlush(BranchSettlementPeriod.builder().rootId(root.getId())
                .branchId(branch.getId()).period(PERIOD).currency("USD")
                .sellerGross(new BigDecimal("80")).commission(new BigDecimal("5"))
                .heldByRoot(new BigDecimal("80")).netTransfer(new BigDecimal("75"))
                .direction(SettlementDirection.ROOT_PAYS_BRANCH).build());
    }

    private org.springframework.test.web.servlet.ResultActions read(Partner partner) throws Exception {
        return mockMvc.perform(get(ROUTE).param("period", PERIOD)
                .header("Authorization", bearer(ownerUserOf(partner))));
    }

    private org.springframework.test.web.servlet.ResultActions close(Partner root, Partner branch) throws Exception {
        return mockMvc.perform(post(ROUTE + "/branches/" + branch.getId() + "/close").param("period", PERIOD)
                .header("Authorization", bearer(ownerUserOf(root))));
    }
}
