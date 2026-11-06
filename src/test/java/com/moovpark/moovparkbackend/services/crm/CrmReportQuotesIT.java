package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.MoneyTotal;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineReport;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Khối báo giá trong báo cáo pipeline (Phase 6 slice 2): chờ duyệt hiện tại, tạo/gửi/chấp nhận trong kỳ, thời gian duyệt
 * p50/p90, phạm vi theo deal và mốc {@code submitted_at} do submit ghi.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=false",
        "app.crm.quotes.link-secret=test-only-quote-link-secret-not-for-production",
        "app.crm.quotes.expiry-enabled=false"})
@ActiveProfiles("test")
class CrmReportQuotesIT extends CrmScopeTestSupport {

    private static final LocalDate MAR_1 = LocalDate.of(2026, 3, 1);
    private static final LocalDate MAR_31 = LocalDate.of(2026, 3, 31);

    @Autowired CrmReportService reportService;
    @Autowired CrmDealService dealService;
    @Autowired CrmQuoteService quoteService;
    @Autowired CrmAccountRepository accountRepository;

    private static java.sql.Timestamp ts(LocalDateTime value) {
        return value == null ? null : java.sql.Timestamp.valueOf(value);
    }

    private static LocalDateTime at(int day, int hour) {
        return LocalDateTime.of(2026, 3, day, hour, 0);
    }

    private Integer deal(User owner, Integer contactId, String value) {
        Integer accountId = contactRepository.findById(contactId).orElseThrow().getAccountId();
        CrmAccount account = accountRepository.findById(accountId).orElseThrow();
        return dealService.create(account, new CreateDeal(contactId, owner.getId(), new BigDecimal(value), null, null),
                owner.getId(), CrmScope.global(null)).deal().id();
    }

    private Integer quote(User creator, Integer dealId, String total, String status, LocalDateTime createdAt,
                          LocalDateTime submittedAt, LocalDateTime sentAt, LocalDateTime acceptedAt) {
        return jdbc.queryForObject("""
                INSERT INTO crm_quotes (deal_id, quote_no, quote_year, country, currency, discount_pct, subtotal, total,
                    valid_until, status, created_by, submitted_at, sent_at, accepted_at, created_at)
                VALUES (?, ?, 2026, 'VN', 'VND', 0, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Integer.class, dealId, "Q-RP2-" + uid().toUpperCase(), new BigDecimal(total),
                new BigDecimal(total), LocalDate.now().plusDays(30), status, creator.getId(), ts(submittedAt),
                ts(sentAt), ts(acceptedAt), ts(createdAt));
    }

    private void approval(Integer quoteId, String level, String decision, LocalDateTime decidedAt) {
        jdbc.update("""
                INSERT INTO crm_quote_approvals (quote_id, quote_revision, level, decision, decided_at, created_at)
                VALUES (?, 1, ?, ?, ?, ?)
                """, quoteId, level, decision, ts(decidedAt), ts(decidedAt));
    }

    private static BigDecimal amount(List<MoneyTotal> money, String currency) {
        return money.stream().filter(m -> currency.equals(m.currency())).map(MoneyTotal::amount).findFirst().orElse(null);
    }

    @Test
    @DisplayName("Pipeline quotes: pending L1/L2 + tiền chờ, flow kỳ, p50/p90 giờ, previous/delta, phạm vi deal")
    void quoteBlockCountsPendingFlowApprovalAndScope() {
        User rep = user("Rep quotes", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        User other = user("Rep quotes other", UserRole.SYSTEM_SALES);
        territory(other, "SG", UserRole.SYSTEM_SALES, false);
        Integer dealId = deal(rep, contact("rq" + uid(), "VN", "Hà Nội", rep.getId()), "1000");
        Integer hiddenDeal = deal(other, contact("rq" + uid(), "SG", null, other.getId()), "999");

        Integer pendingL1 = quote(rep, dealId, "100", "PENDING_L1", at(1, 9), at(1, 10), null, null);
        quote(rep, dealId, "200", "PENDING_L2", at(2, 9), at(2, 10), null, null);
        quote(rep, dealId, "50", "DRAFT", at(3, 9), null, null, null);
        Integer sent = quote(rep, dealId, "300", "SENT", at(4, 7), at(4, 8), at(4, 9), null);
        Integer accepted = quote(rep, dealId, "400", "ACCEPTED", at(5, 7), at(5, 8), at(5, 9), at(10, 11));
        quote(rep, dealId, "500", "ACCEPTED", LocalDateTime.of(2026, 2, 2, 7, 0),
                LocalDateTime.of(2026, 2, 2, 8, 0), LocalDateTime.of(2026, 2, 2, 9, 0),
                LocalDateTime.of(2026, 2, 10, 9, 0));
        Integer hidden = quote(other, hiddenDeal, "777", "PENDING_L1", at(6, 9), at(6, 10), null, null);

        approval(sent, "L1", "APPROVED", at(4, 10));       // 2 giờ từ submitted_at
        approval(accepted, "L1", "APPROVED", at(5, 14));   // 6 giờ từ submitted_at

        PipelineReport report = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, rep.getId(), null);
        var quotes = report.quotes();
        assertEquals(1, quotes.pending().pendingL1());
        assertEquals(1, quotes.pending().pendingL2());
        assertEquals(new BigDecimal("300.00"), amount(quotes.pending().value(), "VND"));
        assertEquals(1, quotes.pending().value().size());
        assertEquals(5, quotes.flow().created());
        assertEquals(2, quotes.flow().sent());
        assertEquals(1, quotes.flow().accepted());
        assertEquals(2, quotes.approvalTime().sample());
        assertEquals(4.0, quotes.approvalTime().p50Hours(), 1e-9);
        assertEquals(5.6, quotes.approvalTime().p90Hours(), 1e-9);

        assertEquals(1, quotes.previous().created());
        assertEquals(1, quotes.previous().sent());
        assertEquals(1, quotes.previous().accepted());
        assertEquals(4, quotes.deltas().created().absolute());
        assertEquals(1, quotes.deltas().sent().absolute());
        assertEquals(0, quotes.deltas().accepted().absolute());

        var crossOwner = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, other.getId(), null);
        assertEquals(0, crossOwner.quotes().pending().pendingL1(), "filter owner không vượt phạm vi");
        assertEquals(0, crossOwner.quotes().flow().created());
        assertTrue(crossOwner.quotes().pending().value().isEmpty());

        var global = reportService.pipeline(rep, CrmScope.global(null), MAR_1, MAR_31, null, null);
        assertTrue(global.quotes().pending().pendingL1() >= 2, "GLOBAL thấy cả báo giá của sales khác");

        assertNotNull(pendingL1);
        assertNotNull(hidden);
    }

    @Test
    @DisplayName("Submit ghi submitted_at; mẫu 0 p50/p90 null")
    void submitRecordsSubmittedAtAndEmptyApprovalIsNull() {
        User rep = user("Rep quote submit", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer dealId = deal(rep, contact("rq" + uid(), "VN", "Hà Nội", rep.getId()), "100");

        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, "RPQ" + uid().toUpperCase(), "Report quote plan " + uid());
        Integer quoteId = quote(rep, dealId, "100", "DRAFT", at(1, 9), null, null, null);
        jdbc.update("""
                INSERT INTO crm_quote_lines (quote_id, plan_id, plan_code, plan_name, billing_cycle, quantity,
                    unit_price, line_total)
                VALUES (?, ?, 'RPQ', 'Report quote plan', 'MONTHLY', 1, 100, 100)
                """, quoteId, planId);

        quoteService.submit(quoteId, rep);

        LocalDateTime submittedAt = jdbc.queryForObject("SELECT submitted_at FROM crm_quotes WHERE id = ?",
                LocalDateTime.class, quoteId);
        assertNotNull(submittedAt, "submit phải ghi mốc chờ duyệt");

        var empty = reportService.pipeline(rep, guard.scopeOf(rep), LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 1), null, null);
        assertEquals(0, empty.quotes().approvalTime().sample());
        assertNull(empty.quotes().approvalTime().p50Hours());
        assertNull(empty.quotes().approvalTime().p90Hours());
    }

    @Test
    @DisplayName("Thời gian duyệt chỉ lấy quyết định CUỐI của revision: PENDING_L2 và L2 từ chối không vào mẫu")
    void approvalSampleUsesFinalDecisionOnly() {
        User rep = user("Rep quote final", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer dealId = deal(rep, contact("rq" + uid(), "VN", "Hà Nội", rep.getId()), "100");

        Integer pendingL2 = quote(rep, dealId, "100", "PENDING_L2", at(1, 8), at(2, 8), null, null);
        Integer rejected = quote(rep, dealId, "100", "REJECTED", at(1, 8), at(3, 8), null, null);
        Integer approved = quote(rep, dealId, "100", "APPROVED", at(1, 8), at(4, 8), null, null);
        Integer sent = quote(rep, dealId, "100", "SENT", at(1, 8), at(5, 8), at(5, 9), null);

        approval(pendingL2, "L1", "APPROVED", at(2, 10));
        approval(rejected, "L1", "APPROVED", at(3, 10));
        approval(rejected, "L2", "REJECTED", at(3, 12));
        approval(approved, "L1", "APPROVED", at(4, 10));
        approval(approved, "L2", "APPROVED", at(4, 12));
        approval(sent, "L1", "APPROVED", at(5, 9));

        var quotes = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null).quotes();
        assertEquals(2, quotes.approvalTime().sample(),
                "chỉ approved (L2 cuối) và sent (L1 cuối); pending L2 và rejected bị loại");
        assertEquals(2.5, quotes.approvalTime().p50Hours(), 1e-9, "trung vị của 4 giờ và 1 giờ");
        assertEquals(3.7, quotes.approvalTime().p90Hours(), 1e-9);
    }

    @Test
    @DisplayName("submitted_at NULL: thời gian duyệt fallback created_at; backfill chọn lần QUOTE_SUBMITTED sớm nhất")
    void missingSubmittedAtFallsBackAndBackfillUsesEarliestAudit() throws Exception {
        User rep = user("Rep quote fallback", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer dealId = deal(rep, contact("rq" + uid(), "VN", "Hà Nội", rep.getId()), "100");

        Integer fallback = quote(rep, dealId, "100", "SENT", at(1, 8), null, at(1, 9), null);
        approval(fallback, "L1", "APPROVED", at(1, 10));
        var fallbackReport = reportService.pipeline(rep, guard.scopeOf(rep), MAR_1, MAR_31, null, null).quotes();
        assertEquals(1, fallbackReport.approvalTime().sample());
        assertEquals(2.0, fallbackReport.approvalTime().p50Hours(), 1e-9,
                "10:00 - created_at 08:00, không phải 0 giờ");

        Integer backfill = quote(rep, dealId, "100", "DRAFT", at(1, 7), null, null, null);
        auditSubmitted(backfill, at(1, 8));
        auditSubmitted(backfill, at(5, 9));
        runV134Backfill();
        LocalDateTime submittedAt = jdbc.queryForObject("SELECT submitted_at FROM crm_quotes WHERE id = ?",
                LocalDateTime.class, backfill);
        assertEquals(at(1, 8), submittedAt, "lần submit sớm nhất, không phải lần gửi lại");
    }

    private void auditSubmitted(Integer quoteId, LocalDateTime at) {
        jdbc.update("INSERT INTO crm_audit_events (action, detail, created_at) VALUES ('QUOTE_SUBMITTED', ?, ?)",
                "{\"quoteId\":" + quoteId + ",\"nextStatus\":\"PENDING_L1\"}", ts(at));
    }

    /** Chạy đúng câu UPDATE backfill trong V134, không chép lại SQL sang test. */
    private void runV134Backfill() throws Exception {
        try (InputStream in = Objects.requireNonNull(
                getClass().getResourceAsStream("/db/migration/V134__crm_report_slice2_indexes.sql"))) {
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            for (String raw : sql.split(";")) {
                String statement = raw.replaceAll("(?m)^\\s*--.*$", "").trim();
                if (statement.regionMatches(true, 0, "WITH submitted", 0, 14)) {
                    jdbc.update(statement);
                    return;
                }
            }
        }
        throw new IllegalStateException("Không tìm thấy câu backfill submitted_at trong V134");
    }
}
