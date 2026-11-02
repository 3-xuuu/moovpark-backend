package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ExecutiveFinancialCurrencyIT extends RoleAuditTestSupport {
    @Autowired TuitionChargeRepository charges;
    @Autowired PayrollPeriodRepository periods;
    @Autowired PayrollItemRepository payroll;

    @Test
    void overdueUsdChargeBlocksEveryMatrixConsumer() throws Exception {
        var root = root(); var branch = branchOf(root, "debt");
        charge(branch, "USD", LocalDate.of(2026, 1, 1));
        for (String route : new String[]{"branch-matrix", "overview", "branch-matrix.xlsx", "branch-matrix.pdf"}) {
            report(root, route).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED"));
        }
    }

    @Test
    void knownDebtKeepsSnapshotAndIgnoresUnselectedSibling() throws Exception {
        var root = root(); var own = branchOf(root, "own"); var sibling = branchOf(root, "other");
        charge(own, "VND", LocalDate.of(2026, 1, 1)); charge(sibling, "USD", LocalDate.of(2026, 1, 1));
        report(own, "branch-matrix").andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").value("VND"))
                .andExpect(jsonPath("$.rows[0].metrics.RECEIVABLE_OVERDUE.value").value(100))
                .andExpect(jsonPath("$.rows[0].metrics.RECEIVABLE_OVERDUE.previousValue").isEmpty());
    }

    @Test
    void lockedPayrollWithDifferentItemCurrencyBlocksMatrix() throws Exception {
        var root = root(); var branch = branchOf(root, "payroll");
        var user = staffOf(branch, StaffRole.ACCOUNTANT);
        var staff = staffRepository.findByUserId(user.getId()).orElseThrow();
        var period = periods.saveAndFlush(PayrollPeriod.builder().partnerId(root.getId())
                .period(LocalDate.of(2026, 9, 1)).currency("VND").status(PayrollPeriodStatus.LOCKED).build());
        payroll.saveAndFlush(PayrollItem.builder().periodId(period.getId()).partnerId(branch.getId())
                .staffId(staff.getId()).itemType(PayrollItemType.BASE).amount(BigDecimal.TEN).currency("USD").build());
        report(root, "branch-matrix").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED"));
    }

    private Partner root() {
        var p = rootCenter("financial-currency"); p.setCountry("VN"); return partnerRepository.save(p);
    }
    private void charge(Partner branch, String currency, LocalDate due) {
        var clazz = classOf(branch); var student = studentOf(branch, null);
        var reg = registrationRequestRepository.save(RegistrationRequest.builder().partnerId(branch.getId())
                .studentId(student.getId()).classId(clazz.getId()).status(RegistrationStatus.PAID).build());
        charges.saveAndFlush(TuitionCharge.builder().partnerId(branch.getId()).registrationRequestId(reg.getId())
                .studentId(student.getId()).classId(clazz.getId()).baseAmount(new BigDecimal("100"))
                .totalAmount(new BigDecimal("100")).currencyCode(currency).status(TuitionChargeStatus.DUE).dueDate(due).build());
    }
    private org.springframework.test.web.servlet.ResultActions report(Partner caller, String route) throws Exception {
        return mockMvc.perform(get("/api/executive/" + route).param("fromDate", "2026-09-01")
                .param("toDate", "2026-09-30").header("Authorization", bearer(ownerUserOf(caller))));
    }
}
