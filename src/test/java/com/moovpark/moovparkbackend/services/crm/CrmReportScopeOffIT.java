package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cờ phạm vi dữ liệu TẮT (mặc định cũ): báo cáo vẫn không mở toàn cầu cho sales. Admin/marketing giữ GLOBAL; sales bị
 * hạ về REP ngay trong service, không đổi phạm vi các màn CRM khác.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmReportScopeOffIT {

    @Autowired CrmReportService reportService;
    @Autowired CrmScopeService scopeService;
    @Autowired CrmContactService contactService;
    @Autowired CrmDealService dealService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmAccountRepository accountRepository;
    @Autowired UserRepository userRepository;
    @Autowired JdbcTemplate jdbc;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User user(UserRole role) {
        String email = "report-off-" + uid() + "@test.local";
        return userRepository.save(User.builder().username(email).email(email).password("{noop}x").fullName("U")
                .isActive(true).roles(Set.of(role)).build());
    }

    private Integer contact(User owner) {
        Integer id = contactService.create(new CreateContact("report-off-" + uid() + "@example.com", "TT " + uid(), "Lan",
                null, null, "AX", "test")).id();
        jdbc.update("UPDATE crm_contacts SET owner_user_id = ?, owner_assigned_at = ? WHERE id = ?", owner.getId(),
                Timestamp.valueOf(LocalDateTime.now()), id);
        return id;
    }

    private void deal(User owner, Integer contactId) {
        CrmAccount account = accountRepository.findById(contactRepository.findById(contactId).orElseThrow().getAccountId())
                .orElseThrow();
        dealService.create(account, new CreateDeal(contactId, owner.getId(), new BigDecimal("10"), null, null), owner.getId(),
                CrmScope.global(null));
    }

    private void sla(Integer contactId) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("UPDATE crm_contacts SET sla_status = 'MET', sla_started_at = ?, sla_due_at = ?, "
                        + "first_response_at = ? WHERE id = ?", Timestamp.valueOf(now.minusMinutes(10)),
                Timestamp.valueOf(now.plusHours(6)), Timestamp.valueOf(now.minusMinutes(5)), contactId);
    }

    @Test
    @DisplayName("Cờ tắt: sales chỉ thấy báo cáo REP; admin và marketing vẫn GLOBAL")
    void salesReportsStayRepWhileAdminAndMarketingStayGlobal() {
        assertFalse(scopeService.enabled());
        User sales = user(UserRole.SYSTEM_SALES);
        User other = user(UserRole.SYSTEM_SALES);
        User admin = user(UserRole.SYSTEM_ADMIN);
        User marketing = user(UserRole.SYSTEM_MARKETING);
        Integer salesContact = contact(sales);
        Integer otherContact = contact(other);
        deal(sales, salesContact);
        deal(other, otherContact);
        sla(salesContact);
        sla(otherContact);

        LocalDate from = LocalDate.now().withDayOfMonth(1);
        LocalDate to = LocalDate.now();

        var salesPipeline = reportService.pipeline(sales, scopeService.of(sales), from, to, null, "AX");
        assertEquals("REP", salesPipeline.meta().scopeLevel());
        assertEquals(1, salesPipeline.open().deals(), "sales không được thấy deal của sales khác khi cờ tắt");
        assertEquals(1, reportService.funnel(sales, scopeService.of(sales), from, to, null, "AX").cohort().deals());
        assertEquals(1, reportService.activity(sales, scopeService.of(sales), from, to, null, "AX", "DAY")
                .totals().contactsNew());
        assertEquals(1, reportService.responseTime(sales, scopeService.of(sales), from, to, null, "AX").totals().sample());

        var adminPipeline = reportService.pipeline(admin, scopeService.of(admin), from, to, null, "AX");
        assertEquals("GLOBAL", adminPipeline.meta().scopeLevel());
        assertEquals(2, adminPipeline.open().deals());
        assertEquals(2, reportService.funnel(admin, scopeService.of(admin), from, to, null, "AX").cohort().deals());
        assertEquals(2, reportService.activity(admin, scopeService.of(admin), from, to, null, "AX", "DAY")
                .totals().contactsNew());
        assertEquals(2, reportService.responseTime(admin, scopeService.of(admin), from, to, null, "AX").totals().sample());

        var marketingPipeline = reportService.pipeline(marketing, scopeService.of(marketing), from, to, null, "AX");
        assertEquals("GLOBAL", marketingPipeline.meta().scopeLevel());
        assertEquals(2, marketingPipeline.open().deals());
        assertEquals(2, reportService.funnel(marketing, scopeService.of(marketing), from, to, null, "AX").cohort().deals());
        assertEquals(2, reportService.activity(marketing, scopeService.of(marketing), from, to, null, "AX", "DAY")
                .totals().contactsNew());
        assertEquals(2, reportService.responseTime(marketing, scopeService.of(marketing), from, to, null, "AX")
                .totals().sample());
        assertTrue(scopeService.of(sales).isGlobal(), "scope chung vẫn GLOBAL để không đổi các màn khác");
    }
}
