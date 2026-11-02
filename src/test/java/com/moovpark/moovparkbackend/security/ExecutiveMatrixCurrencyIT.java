package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExecutiveMatrixCurrencyIT extends RoleAuditTestSupport {
    @Autowired RevenueLedgerRepository revenue;

    private Partner root(String name) {
        var root = rootCenter(name);
        root.setCountry("VN");
        return partnerRepository.save(root);
    }

    private void entry(Partner root, Partner branch, String currency, String amount, LocalDateTime at) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId()).zoneId(branch.getId())
                .custodianNodeId(root.getId()).occurredAt(at).sourceType(RevenueSourceType.GUEST_ORDER).sourceRefId(1)
                .grossAmount(gross).complexNet(BigDecimal.ZERO).zoneNet(gross).currencyCode(currency).build());
    }

    private org.springframework.test.web.servlet.ResultActions report(Partner caller, String route) throws Exception {
        return mockMvc.perform(get("/api/executive/" + route).param("fromDate", "2026-09-01")
                .param("toDate", "2026-09-30").header("Authorization", bearer(ownerUserOf(caller))));
    }

    @Test
    void matrixRetainsKnownCurrentPreviousRevenueAndCurrencyThroughAsyncProxy() throws Exception {
        var root = root("matrix-known"); var branch = branchOf(root, "known");
        entry(root, branch, "VND", "60", LocalDateTime.of(2026, 9, 1, 0, 0));
        entry(root, branch, "VND", "40", LocalDateTime.of(2026, 8, 2, 0, 0));
        report(root, "branch-matrix").andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").value("VND"))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(60))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.previousValue").value(40))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.deltaPercent").value(50));
    }

    @Test
    void previousPeriodUnknownZeroBlocksMatrixAndExports() throws Exception {
        var root = root("matrix-unknown"); var branch = branchOf(root, "unknown");
        entry(root, branch, "VND", "60", LocalDateTime.of(2026, 9, 10, 12, 0));
        entry(root, branch, null, "0", LocalDateTime.of(2026, 8, 10, 12, 0));
        for (String route : new String[]{"branch-matrix", "overview", "branch-matrix.xlsx", "branch-matrix.pdf"}) {
            report(root, route).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED"));
        }
    }

    @Test
    void knownLedgerCurrencyDifferentFromConfiguredMatrixRequiresReview() throws Exception {
        var root = root("matrix-mislabeled"); var branch = branchOf(root, "usd");
        entry(root, branch, "USD", "100", LocalDateTime.of(2026, 9, 10, 12, 0));
        report(root, "branch-matrix").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED"));
    }

    @Test
    void branchDoesNotInheritUnselectedSiblingCurrency() throws Exception {
        var root = root("matrix-scope"); var own = branchOf(root, "own"); var sibling = branchOf(root, "other");
        entry(root, own, "VND", "60", LocalDateTime.of(2026, 9, 10, 12, 0));
        entry(root, sibling, "USD", "100", LocalDateTime.of(2026, 9, 10, 12, 0));
        report(own, "branch-matrix").andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].branchId").value(own.getId()))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(60));
    }
}
