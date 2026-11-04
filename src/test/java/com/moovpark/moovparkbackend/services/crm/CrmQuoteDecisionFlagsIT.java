package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.CreateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.QuoteLineInput;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteDetail;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nút duyệt L1/L2 phải đúng cả khi {@code APP_CRM_SCOPE_ENABLED=false}: quyền quản lý nước được tính độc lập với phạm vi
 * dữ liệu. Test dùng context riêng vì CrmQuoteIT bật cờ scope.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=false", "app.crm.quotes.expiry-enabled=false"})
@ActiveProfiles("test")
class CrmQuoteDecisionFlagsIT extends CrmScopeTestSupport {

    @Autowired CrmQuoteService quoteService;
    @Autowired CrmMetaService metaService;

    private User sales(String country, boolean manager) {
        User u = user(manager ? "Mgr" : "Rep", UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, manager);
        return u;
    }

    private User admin() {
        return user("HQ", UserRole.SYSTEM_ADMIN);
    }

    private Integer deal(User owner, String country) {
        String suffix = uid();
        String currency = "VN".equals(country) ? "VND" : "USD";
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id)
                VALUES (?, ?, ?, ?) RETURNING id
                """, Integer.class, "Flags Center " + suffix, "flags-center-" + suffix, country, owner.getId());
        return jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                VALUES (?, ?, ?, ?, 0) RETURNING id
                """, Integer.class, accountId, owner.getId(), country, currency);
    }

    private int plan(long vnd, long usdCents) {
        String suffix = uid();
        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, "FLG" + suffix.toUpperCase(), "Flag plan " + suffix);
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, ?, ?, 0, 0, 0, 0, 0, 0, ?, NULL)
                """, planId, vnd, usdCents, LocalDateTime.now().minusDays(1));
        return planId;
    }

    private QuoteDetail pending(User creator, User viewer, String country, int planId) {
        Integer dealId = deal(creator, country);
        QuoteDetail created = quoteService.create(guard.requireDeal(dealId, creator),
                new CreateQuote(dealId, LocalDate.now().plusDays(30), new BigDecimal("15"),
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))), creator.getId());
        quoteService.submit(created.quote().id(), creator);
        return quoteService.detail(guard.requireQuote(created.quote().id(), viewer), guard.scopeOf(viewer));
    }

    @Test
    @DisplayName("Cờ scope tắt: /me vẫn có managerCountries; manager VN thấy canDecideL1")
    void managerSeesL1WhenScopeFlagOff() {
        User manager = sales("VN", true);
        User rep = sales("VN", false);
        int planId = plan(10_000_000L, 20_000L);
        Integer dealId = deal(rep, "VN");

        QuoteDetail created = quoteService.create(guard.requireDeal(dealId, rep),
                new CreateQuote(dealId, LocalDate.now().plusDays(30), new BigDecimal("15"),
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))), rep.getId());
        quoteService.submit(created.quote().id(), rep);

        var me = metaService.me(manager);
        assertFalse(me.scope().enabled());
        assertEquals(List.of("VN"), me.scope().managerCountries());
        assertTrue(me.scope().countries().isEmpty());

        QuoteDetail detail = quoteService.detail(guard.requireQuote(created.quote().id(), manager),
                guard.scopeOf(manager));
        assertTrue(detail.quote().canDecideL1());
        assertFalse(detail.quote().canDecideL2());
        assertFalse(quoteService.detail(guard.requireQuote(created.quote().id(), rep), guard.scopeOf(rep))
                .quote().canDecideL1(), "người tạo không tự duyệt");
    }

    @Test
    @DisplayName("Admin L1 chỉ khi không còn manager khác người tạo")
    void adminL1OnlyWhenNoEligibleManager() {
        User admin = admin();
        User managerOwner = sales("VN", true);
        int planId = plan(10_000_000L, 20_000L);

        QuoteDetail own = pending(managerOwner, admin, "VN", planId);
        assertEquals(CrmQuoteStatus.PENDING_L1, own.quote().status());
        assertTrue(own.quote().canDecideL1(), "manager duy nhất là creator thì admin duyệt thay");

        User rep = sales("VN", false);
        User otherManager = sales("VN", true);
        QuoteDetail normal = pending(rep, admin, "VN", planId);
        assertEquals(CrmQuoteStatus.PENDING_L1, normal.quote().status());
        assertFalse(normal.quote().canDecideL1(), "còn manager khác creator thì admin không chen L1");
        assertTrue(otherManager.getId() != null);
    }

    @Test
    @DisplayName("L2: admin thường được, chính người duyệt L1 thì không")
    void l2ExcludesL1Approver() {
        User creator = sales("SE", false);
        User admin1 = admin();
        User admin2 = admin();
        int planId = plan(0, 20_000L);

        QuoteDetail pending = pending(creator, admin1, "SE", planId);
        assertEquals(CrmQuoteStatus.PENDING_L1, pending.quote().status());
        assertTrue(pending.quote().canDecideL1(), "nước chưa có manager: admin L1");
        quoteService.approve(pending.quote().id(), admin1, guard.scopeOf(admin1), "L1");

        QuoteDetail byL1 = quoteService.detail(guard.requireQuote(pending.quote().id(), admin1),
                guard.scopeOf(admin1));
        assertEquals(CrmQuoteStatus.PENDING_L2, byL1.quote().status());
        assertFalse(byL1.quote().canDecideL2(), "không tự duyệt L2 sau L1");
        assertTrue(quoteService.detail(guard.requireQuote(pending.quote().id(), admin2), guard.scopeOf(admin2))
                .quote().canDecideL2());
    }
}
