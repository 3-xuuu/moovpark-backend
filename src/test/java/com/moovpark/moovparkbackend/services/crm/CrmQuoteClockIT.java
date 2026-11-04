package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.CreateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.QuoteLineInput;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * "Hôm nay"/năm của báo giá tính theo {@code app.crm.zone}, không theo giờ máy chủ. Test cố định đồng hồ ở 18:30 UTC
 * ngày 31/12/2030 = 01:30 ngày 01/01/2031 giờ VN: năm quote phải là 2031, và báo giá valid_until 31/12/2030 phải hết hạn
 * dù UTC vẫn còn năm cũ.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.quotes.expiry-enabled=false"})
@Import(CrmQuoteClockIT.FixedClockConfig.class)
@ActiveProfiles("test")
class CrmQuoteClockIT extends CrmScopeTestSupport {

    private static final Clock FIXED = Clock.fixed(Instant.parse("2030-12-31T18:30:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        @Primary
        Clock fixedCrmQuoteClock() {
            return FIXED;
        }
    }

    @Autowired CrmQuoteService quoteService;
    @Autowired CrmQuoteExpiryJob expiryJob;

    @BeforeEach
    void resetVn2031() {
        // Hai test tạo quote dùng chung counter VN/2031; reset để không phụ thuộc thứ tự method.
        jdbc.update("DELETE FROM crm_quotes WHERE country = 'VN' AND quote_year = 2031");
        jdbc.update("DELETE FROM crm_quote_counters WHERE country = 'VN' AND quote_year = 2031");
    }

    /** Test dùng chung DB: xoá quote/counter năm 2031 trước mỗi test để số báo giá luôn bắt đầu từ 0001. */
    @BeforeEach
    void resetFixedYearQuotes() {
        jdbc.update("DELETE FROM crm_quotes WHERE quote_year = 2031");
        jdbc.update("DELETE FROM crm_quote_counters WHERE quote_year = 2031");
    }

    @Test
    @DisplayName("Năm báo giá theo giờ CRM: 31/12 UTC nhưng đã sang 01/01 VN → quote năm 2031")
    void quoteYearUsesCrmZone() {
        User rep = user("ClockRep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id) VALUES (?, ?, 'VN', ?) RETURNING id
                """, Integer.class, "Clock Center " + uid(), "clock-center-" + uid(), rep.getId());
        Integer dealId = jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                VALUES (?, ?, 'VN', 'VND', 0) RETURNING id
                """, Integer.class, accountId, rep.getId());
        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, "CLK" + uid().toUpperCase(), "Clock plan");
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, 1000000, 0, 0, 0, 0, 0, 0, 0, ?, NULL)
                """, planId, LocalDateTime.now().minusDays(1));

        var quote = quoteService.create(guard.requireDeal(dealId, rep),
                new CreateQuote(dealId, LocalDate.of(2031, 1, 2), BigDecimal.ZERO,
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))), rep.getId());

        assertEquals("Q-VN-2031-0001", quote.quote().quoteNo());
    }

    @Test
    @DisplayName("Khung giá plan_pricing đọc theo giờ server, không theo giờ CRM")
    void pricingWindowUsesServerClock() {
        TimeZone previous = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            User rep = user("PriceRep", UserRole.SYSTEM_SALES);
            territory(rep, "VN", UserRole.SYSTEM_SALES, false);
            Integer accountId = jdbc.queryForObject("""
                    INSERT INTO crm_accounts (name, name_key, country, owner_user_id) VALUES (?, ?, 'VN', ?) RETURNING id
                    """, Integer.class, "Price Center " + uid(), "price-center-" + uid(), rep.getId());
            Integer dealId = jdbc.queryForObject("""
                    INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                    VALUES (?, ?, 'VN', 'VND', 0) RETURNING id
                    """, Integer.class, accountId, rep.getId());
            Integer planId = jdbc.queryForObject("""
                    INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                    VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                    """, Integer.class, "PRC" + uid().toUpperCase(), "Price plan");
            // Cửa sổ giá chỉ mở quanh giờ server (2026); đồng hồ CRM đang ở 2031 nên query theo CRM sẽ trượt.
            jdbc.update("""
                    INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                        extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                        student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                    VALUES (?, 1000000, 0, 0, 0, 0, 0, 0, 0, ?, ?)
                    """, planId, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));

            var quote = quoteService.create(guard.requireDeal(dealId, rep),
                    new CreateQuote(dealId, LocalDate.of(2031, 1, 2), BigDecimal.ZERO,
                            List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))), rep.getId());

            assertEquals(0, new BigDecimal("1000000.00").compareTo(quote.quote().total()));
        } finally {
            TimeZone.setDefault(previous);
        }
    }

    @Test
    @DisplayName("Job hết hạn dùng ngày CRM: valid_until 31/12/2030 hết hạn khi VN đã sang 01/01/2031")
    void expiryJobUsesCrmZone() {
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country) VALUES (?, ?, 'VN') RETURNING id
                """, Integer.class, "Clock Expiry " + uid(), "clock-expiry-" + uid());
        Integer dealId = jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, country, currency, value) VALUES (?, 'VN', 'VND', 0) RETURNING id
                """, Integer.class, accountId);
        Integer quoteId = jdbc.queryForObject("""
                INSERT INTO crm_quotes (deal_id, quote_no, quote_year, country, currency, discount_pct, subtotal, total,
                    valid_until, pricing_snapshot, status, sent_at)
                VALUES (?, ?, 2030, 'VN', 'VND', 0, 0, 0, DATE '2030-12-31', '{}'::jsonb, 'SENT', now())
                RETURNING id
                """, Integer.class, dealId, "Q-CLOCK-" + uid().toUpperCase());

        expiryJob.runLocked();

        String status = jdbc.queryForObject("SELECT status FROM crm_quotes WHERE id = ?", String.class, quoteId);
        assertEquals(CrmQuoteStatus.EXPIRED.name(), status);
    }
}
