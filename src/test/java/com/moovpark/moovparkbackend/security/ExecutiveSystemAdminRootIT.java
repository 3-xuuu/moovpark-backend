package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TC-E-18: SYSTEM_ADMIN reads /api/executive/* for ONE chosen tenant root, tenants stay isolated. */
class ExecutiveSystemAdminRootIT extends RoleAuditTestSupport {
    @Autowired RevenueLedgerRepository revenue;

    private Partner root(String name) {
        var root = rootCenter(name);
        root.setCountry("VN");
        return partnerRepository.save(root);
    }

    private void sale(Partner root, Partner branch, String amount) {
        var gross = new BigDecimal(amount);
        revenue.saveAndFlush(RevenueLedger.builder().complexId(root.getId()).zoneId(branch.getId())
                .custodianNodeId(root.getId()).occurredAt(LocalDateTime.of(2026, 9, 10, 12, 0))
                .sourceType(RevenueSourceType.GUEST_ORDER).sourceRefId(1).grossAmount(gross)
                .complexNet(BigDecimal.ZERO).zoneNet(gross).currencyCode("VND").build());
    }

    private ResultActions call(User caller, String route, Integer rootId) throws Exception {
        var req = get("/api/executive/" + route).param("fromDate", "2026-09-01").param("toDate", "2026-09-30")
                .header("Authorization", bearer(caller));
        if (rootId != null) req.param("rootId", String.valueOf(rootId));
        return mockMvc.perform(req);
    }

    @Test
    void systemAdminMustChooseRoot() throws Exception {
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        for (String route : new String[]{"branch-matrix", "overview", "trend", "branch-matrix.xlsx", "branch-matrix.pdf"}) {
            call(admin, route, null).andExpect(status().isBadRequest());
        }
    }

    @Test
    void systemAdminSeesOnlyTheChosenRootAndCacheDoesNotLeakAcrossRoots() throws Exception {
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        var rootA = root("exec-a"); var branchA = branchOf(rootA, "a1"); sale(rootA, branchA, "60");
        var rootB = root("exec-b"); var branchB = branchOf(rootB, "b1"); sale(rootB, branchB, "7");

        call(admin, "branch-matrix", rootA.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].branchId").value(branchA.getId()))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(60));
        call(admin, "branch-matrix", rootB.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1))
                .andExpect(jsonPath("$.rows[0].branchId").value(branchB.getId()))
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(7));
        call(admin, "branch-matrix", rootA.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].metrics.REVENUE.value").value(60));
        for (String route : new String[]{"overview", "trend", "branch-matrix.xlsx", "branch-matrix.pdf"}) {
            call(admin, route, rootA.getId()).andExpect(status().isOk());
        }
        call(admin, "branches/" + branchA.getId() + "/snapshot", rootA.getId()).andExpect(status().isOk());
        call(admin, "branches/" + branchB.getId() + "/snapshot", rootA.getId()).andExpect(status().isForbidden());
    }

    @Test
    void systemAdminCannotUseABranchOrUnknownIdAsRoot() throws Exception {
        var admin = user("sysadmin", UserRole.SYSTEM_ADMIN);
        var root = root("exec-c"); var branch = branchOf(root, "c1");
        call(admin, "branch-matrix", branch.getId()).andExpect(status().isNotFound());
        call(admin, "branch-matrix", 987654321).andExpect(status().isNotFound());
    }

    @Test
    void tenantRolesKeepTheirOwnTenantAndRejectAnotherRootId() throws Exception {
        var rootA = root("exec-d"); var branchA = branchOf(rootA, "d1"); sale(rootA, branchA, "60");
        var rootB = root("exec-e"); var branchB = branchOf(rootB, "e1"); sale(rootB, branchB, "7");

        call(ownerUserOf(rootA), "branch-matrix", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].branchId").value(branchA.getId()));
        call(ownerUserOf(rootA), "branch-matrix", rootA.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].branchId").value(branchA.getId()));
        for (String route : new String[]{"branch-matrix", "overview", "trend", "branch-matrix.xlsx", "branch-matrix.pdf"}) {
            call(ownerUserOf(rootA), route, rootB.getId()).andExpect(status().isForbidden());
            call(ownerUserOf(branchA), route, rootB.getId()).andExpect(status().isForbidden());
        }
        call(ownerUserOf(branchA), "branch-matrix", rootA.getId()).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows.length()").value(1));
    }
}
