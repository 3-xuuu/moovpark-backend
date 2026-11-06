package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.CreateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.QuoteLineInput;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpdateQuote;
import com.moovpark.moovparkbackend.dto.request.CrmQuoteRequests.UpsertDiscountPolicy;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteDetail;
import com.moovpark.moovparkbackend.dto.response.CrmQuoteResponses.QuoteSendResult;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalDecision;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteApprovalLevel;
import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Báo giá và duyệt chiết khấu (Phase D).
 *
 * <p>Mỗi test dùng nước DK và một bộ người dùng riêng; policy bị xoá sau mỗi test để không đổi đường duyệt của test
 * khác. DB test dùng chung giữa các lớp nên không assert theo số dòng toàn bảng, chỉ theo id vừa tạo.</p>
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.leads.enabled=false",
        "app.crm.quotes.link-secret=test-only-quote-link-secret-not-for-production",
        "app.crm.quotes.expiry-enabled=false",
        "app.crm.markets.DK.quote-entity.name=MoovPark Test DK",
        "app.crm.markets.DK.quote-entity.address=1 Test Street, Copenhagen",
        "app.crm.markets.DK.quote-entity.tax-id=DK12345678"})
@ActiveProfiles("test")
class CrmQuoteIT extends CrmScopeTestSupport {

    private static final String COUNTRY = "DK";
    private static final BigDecimal MONTHLY_USD = new BigDecimal("200.00");

    @Autowired CrmQuoteService quoteService;
    @Autowired CrmQuoteExpiryJob expiryJob;
    @Autowired CrmQuotePdfService quotePdfService;
    @Autowired CrmAgendaService agendaService;

    @BeforeEach
    void resetQuoteNumbers() {
        // Các test đếm số dùng chung vài nước; xoá quote + counter trước mỗi test để không phụ thuộc thứ tự method.
        jdbc.update("DELETE FROM crm_quotes WHERE country IN ('VN', 'SG', 'PL', 'FI', 'AT')");
        jdbc.update("DELETE FROM crm_quote_counters WHERE country IN ('VN', 'SG', 'PL', 'FI', 'AT')");
    }

    @AfterEach
    void cleanPolicies() {
        // Chỉ xoá khung riêng của nước test. Khung toàn cầu là seed của migration V129, giữ lại cho test seed và
        // cho các lớp test khác; xoá nó sẽ làm mất dữ liệu mặc định của môi trường.
        jdbc.update("DELETE FROM crm_discount_policies WHERE country IN (?, ?)", COUNTRY, "SE");
    }

    private User sales(String name, boolean manager) {
        return salesIn(name, COUNTRY, manager);
    }

    private User salesIn(String name, String country, boolean manager) {
        User u = user(name, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, manager);
        return u;
    }

    private User hq() {
        return user("HQ", UserRole.SYSTEM_ADMIN);
    }

    /** Account + deal tối thiểu, đủ cho khoá ngoại và phạm vi dữ liệu. */
    private Integer deal(User owner) {
        return dealIn(owner, COUNTRY);
    }

    private Integer dealIn(User owner, String country) {
        String suffix = uid();
        String currency = "VN".equals(country) ? "VND" : "USD";
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id)
                VALUES (?, ?, ?, ?) RETURNING id
                """, Integer.class, "Quote Center " + suffix, "quote-center-" + suffix, country, owner.getId());
        return jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value)
                VALUES (?, ?, ?, ?, 0) RETURNING id
                """, Integer.class, accountId, owner.getId(), country, currency);
    }

    /** Gói + một dòng giá đang hiệu lực; trả id gói. */
    private int plan() {
        return plan(0, 20000);
    }

    private int plan(long vnd, long usdCents) {
        String code = "QP" + uid().toUpperCase();
        Integer planId = jdbc.queryForObject("""
                INSERT INTO subscription_plans (code, display_name, features, is_active, is_purchasable, min_partners, sort_order)
                VALUES (?, ?, '[]'::jsonb, true, true, 1, 999) RETURNING id
                """, Integer.class, code, "Quote plan " + code);
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, ?, ?, 0, 0, 0, 0, 0, 0, ?, NULL)
                """, planId, vnd, usdCents, LocalDateTime.now().minusDays(1));
        return planId;
    }

    private void policy(User admin, int planId, String repMax, String managerMax) {
        policyIn(COUNTRY, admin, planId, repMax, managerMax);
    }

    private void policyIn(String country, User admin, int planId, String repMax, String managerMax) {
        quoteService.upsertPolicy(new UpsertDiscountPolicy(country, planId, new BigDecimal(repMax),
                new BigDecimal(managerMax)), admin.getId());
    }

    private QuoteDetail create(User actor, Integer dealId, int planId, String discount, int quantity) {
        return quoteService.create(guard.requireDeal(dealId, actor),
                new CreateQuote(dealId, LocalDate.now().plusDays(30), new BigDecimal(discount),
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, quantity))), actor.getId());
    }

    private com.moovpark.moovparkbackend.models.CrmQuote reload(User viewer, Integer quoteId) {
        return guard.requireQuote(quoteId, viewer);
    }

    private static String pdfText(byte[] pdf) throws Exception {
        try (PDDocument doc = PDDocument.load(pdf)) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private long notifications(Integer userId, Integer quoteId) {
        Long n = jdbc.queryForObject("""
                SELECT count(*) FROM crm_notifications
                WHERE user_id = ? AND type = 'QUOTE_APPROVAL_NEEDED'
                  AND (payload::jsonb ->> 'quoteId')::int = ?
                """, Long.class, userId, quoteId);
        return n == null ? 0 : n;
    }

    @Test
    @DisplayName("Rep đặt 5% khi khung rep 0% → PENDING_L1 và báo giám đốc nước")
    void repOverRepCap_goesPendingL1() {
        User rep = sales("Rep", false);
        User manager = sales("Manager", true);
        User admin = hq();
        int planId = plan();
        policy(admin, planId, "0", "10");
        Integer dealId = deal(rep);

        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        assertEquals(CrmQuoteStatus.DRAFT, created.quote().status());

        QuoteDetail submitted = quoteService.submit(created.quote().id(), rep);

        assertEquals(CrmQuoteStatus.PENDING_L1, submitted.quote().status());
        assertEquals(1, notifications(manager.getId(), created.quote().id()));
        assertEquals(0, notifications(rep.getId(), created.quote().id()));
    }

    @Test
    @DisplayName("Giám đốc duyệt mức vượt khung giám đốc → PENDING_L2, HQ duyệt → APPROVED")
    void managerApprovalOverManagerCap_goesPendingL2_thenHqApproves() {
        User rep = sales("Rep", false);
        User manager = sales("Manager", true);
        User admin = hq();
        int planId = plan();
        policy(admin, planId, "0", "10");
        Integer dealId = deal(rep);

        QuoteDetail created = create(rep, dealId, planId, "15", 1);
        quoteService.submit(created.quote().id(), rep);

        // Nước có giám đốc: admin không được chen vào duyệt L1.
        assertThrows(ForbiddenException.class, () -> quoteService.approve(
                created.quote().id(), admin, guard.scopeOf(admin), "admin L1"));

        QuoteDetail afterManager = quoteService.approve(created.quote().id(), manager,
                guard.scopeOf(manager), "Đồng ý, chuyển HQ");
        assertEquals(CrmQuoteStatus.PENDING_L2, afterManager.quote().status());
        assertTrue(afterManager.approvals().stream().anyMatch(a ->
                a.level() == CrmQuoteApprovalLevel.L1 && a.decision() == CrmQuoteApprovalDecision.APPROVED));
        assertEquals(1, notifications(admin.getId(), created.quote().id()));

        QuoteDetail afterHq = quoteService.approve(created.quote().id(), admin,
                guard.scopeOf(admin), "HQ duyệt");
        assertEquals(CrmQuoteStatus.APPROVED, afterHq.quote().status());
        assertTrue(afterHq.approvals().stream().anyMatch(a ->
                a.level() == CrmQuoteApprovalLevel.L2 && a.decision() == CrmQuoteApprovalDecision.APPROVED));
    }

    @Test
    @DisplayName("Mức trong khung rep → APPROVED ngay khi gửi duyệt, ghi duyệt AUTO")
    void withinRepCap_autoApprovedOnSubmit() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);

        QuoteDetail created = quoteService.create(
                guard.requireDeal(dealId, rep),
                new CreateQuote(dealId, LocalDate.now().plusDays(30), new BigDecimal("5"), "Ghi chú test",
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))),
                rep.getId());
        assertEquals("Ghi chú test", created.quote().note());
        QuoteDetail submitted = quoteService.submit(created.quote().id(), rep);

        assertEquals(CrmQuoteStatus.APPROVED, submitted.quote().status());
        assertTrue(submitted.approvals().stream().anyMatch(a ->
                a.level() == CrmQuoteApprovalLevel.AUTO && a.decision() == CrmQuoteApprovalDecision.APPROVED));
    }

    @Test
    @DisplayName("Sửa báo giá đã duyệt → về DRAFT và phải duyệt lại")
    void editingApprovedQuote_revertsToDraft() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);

        QuoteDetail edited = quoteService.update(
                created.quote().id(),
                new UpdateQuote(LocalDate.now().plusDays(30), new BigDecimal("8"),
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))),
                rep.getId(), CrmScope.global(rep.getId()));

        assertEquals(CrmQuoteStatus.DRAFT, edited.quote().status());
        assertEquals(0, new BigDecimal("8.00").compareTo(edited.quote().discountPct()));
        assertEquals(0, new BigDecimal("184.00").compareTo(edited.quote().total()));
        // Approval cũ giữ đúng số đã duyệt, quote đã lên revision mới.
        var auto = edited.approvals().stream()
                .filter(a -> a.level() == CrmQuoteApprovalLevel.AUTO).findFirst().orElseThrow();
        assertEquals(1, auto.revision());
        assertEquals(0, new BigDecimal("190.00").compareTo(auto.total()));
        Long revision = jdbc.queryForObject("SELECT revision FROM crm_quotes WHERE id = ?", Long.class,
                created.quote().id());
        assertEquals(2L, revision);
    }

    @Test
    @DisplayName("Đổi giá gói sau khi tạo không làm đổi đơn giá và tổng của báo giá cũ")
    void priceChangeAfterCreate_doesNotChangeOldQuote() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);

        QuoteDetail created = create(rep, dealId, planId, "5", 2);
        assertEquals(0, new BigDecimal("400.00").compareTo(created.quote().subtotal()));
        assertEquals(0, new BigDecimal("380.00").compareTo(created.quote().total()));
        assertEquals(0, MONTHLY_USD.compareTo(created.lines().get(0).unitPrice()));

        // Đóng dòng giá cũ rồi thêm giá mới: báo giá đã chốt vẫn phải đọc đơn giá cũ.
        jdbc.update("UPDATE plan_pricing SET valid_to = ? WHERE plan_id = ? AND valid_to IS NULL",
                LocalDateTime.now(), planId);
        jdbc.update("""
                INSERT INTO plan_pricing (plan_id, base_price_vnd, base_price_sgd_cents, discount_percent,
                    extra_partner_price_vnd, extra_partner_price_sgd_cents, student_block_price_vnd,
                    student_block_price_sgd_cents, yearly_discount_percent, valid_from, valid_to)
                VALUES (?, 0, 30000, 0, 0, 0, 0, 0, 0, ?, NULL)
                """, planId, LocalDateTime.now());

        QuoteDetail again = quoteService.detail(reload(rep, created.quote().id()), guard.scopeOf(rep));
        assertEquals(0, MONTHLY_USD.compareTo(again.lines().get(0).unitPrice()));
        assertEquals(0, new BigDecimal("400.00").compareTo(again.quote().subtotal()));
        assertEquals(0, new BigDecimal("380.00").compareTo(again.quote().total()));
    }

    @Test
    @DisplayName("Gửi lại sau khi mất response: cùng quote trả lại cùng token, không đổi trạng thái")
    void sendTwice_returnsSameLink() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);

        QuoteSendResult first = quoteService.send(created.quote().id(), rep);
        QuoteSendResult second = quoteService.send(created.quote().id(), rep);

        assertEquals(first.token(), second.token());
        assertEquals(first.publicUrl(), second.publicUrl());
        assertEquals(CrmQuoteStatus.SENT, quoteService.publicView(second.token()).status());
    }

    @Test
    @DisplayName("Gửi khách bằng link ký, khách chấp nhận → ACCEPTED và deal WON đúng tổng báo giá")
    void customerAccepts_linkSigned_dealWonWithQuoteTotal() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);

        QuoteSendResult sent = quoteService.send(created.quote().id(), rep);
        assertTrue(sent.publicUrl().contains(sent.token()));
        assertEquals(CrmQuoteStatus.SENT, quoteService.publicView(sent.token()).status());

        var accepted = quoteService.accept(sent.token());
        assertEquals(CrmQuoteStatus.ACCEPTED, accepted.status());
        // Bấm lại link sau khi đã chấp nhận: idempotent, trả 200 cùng trạng thái chứ không 400.
        assertEquals(CrmQuoteStatus.ACCEPTED, quoteService.accept(sent.token()).status());
        // Đã ACCEPTED thì reject không được coi là thành công.
        assertThrows(ConflictException.class, () -> quoteService.rejectByCustomer(sent.token(), "đổi ý"));

        var row = jdbc.queryForMap("SELECT stage, value FROM crm_deals WHERE id = ?", dealId);
        assertEquals("WON", row.get("stage"));
        assertEquals(0, new BigDecimal("190.00").compareTo((BigDecimal) row.get("value")));
    }

    @Test
    @DisplayName("Khách từ chối trên link → REJECTED")
    void customerRejects_linkSigned() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);
        QuoteSendResult sent = quoteService.send(created.quote().id(), rep);

        var rejected = quoteService.rejectByCustomer(sent.token(), "Ngân sách chưa duyệt");
        assertEquals(CrmQuoteStatus.REJECTED, rejected.status());
        assertEquals(CrmQuoteStatus.REJECTED, quoteService.rejectByCustomer(sent.token(), "lần 2").status());
        assertThrows(ConflictException.class, () -> quoteService.accept(sent.token()));
    }

    @Test
    @DisplayName("Không tự duyệt báo giá của chính mình")
    void cannotApproveOwnQuote() {
        User manager = sales("Manager", true);
        User admin = hq();
        int planId = plan();
        policy(admin, planId, "0", "10");
        Integer dealId = deal(manager);
        QuoteDetail created = create(manager, dealId, planId, "15", 1);
        quoteService.submit(created.quote().id(), manager);

        assertThrows(ForbiddenException.class, () -> quoteService.approve(
                created.quote().id(), manager, guard.scopeOf(manager), "Tự duyệt"));
        // Giám đốc duy nhất là người tạo: danh sách duyệt L1 phải rơi về admin, không rỗng.
        assertTrue(notifications(admin.getId(), created.quote().id()) >= 1);
        // Và admin phải duyệt L1 thay được, nếu không quote kẹt PENDING_L1.
        assertEquals(CrmQuoteStatus.PENDING_L2, quoteService.approve(
                created.quote().id(), admin, guard.scopeOf(admin), "Admin duyệt thay L1").quote().status());
    }

    @Test
    @DisplayName("Khung toàn cầu (country/planId null) áp cho mọi nước/gói và upsert sửa dòng cũ")
    void globalPolicy_appliesAndUpsertDoesNotDuplicate() {
        User rep = sales("Rep", false);
        User admin = hq();
        int planId = plan();
        quoteService.upsertPolicy(new UpsertDiscountPolicy(null, null, new BigDecimal("10"),
                new BigDecimal("20")), admin.getId());
        quoteService.upsertPolicy(new UpsertDiscountPolicy(null, null, new BigDecimal("0"),
                new BigDecimal("10")), admin.getId());
        Long rows = jdbc.queryForObject("""
                SELECT count(*) FROM crm_discount_policies WHERE country IS NULL AND plan_id IS NULL
                """, Long.class);
        assertEquals(1, rows);

        QuoteDetail created = create(rep, deal(rep), planId, "5", 1);
        QuoteDetail submitted = quoteService.submit(created.quote().id(), rep);
        assertEquals(CrmQuoteStatus.PENDING_L1, submitted.quote().status());
    }

    @Test
    @DisplayName("Báo giá đã gửi quá hạn → EXPIRED khi khách mở link")
    void sentQuotePastValidUntil_becomesExpired() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);
        QuoteSendResult sent = quoteService.send(created.quote().id(), rep);

        jdbc.update("UPDATE crm_quotes SET valid_until = ? WHERE id = ?",
                LocalDate.now().minusDays(1), created.quote().id());

        assertEquals(CrmQuoteStatus.EXPIRED, quoteService.publicView(sent.token()).status());
        assertThrows(ConflictException.class, () -> quoteService.accept(sent.token()));
        assertThrows(ConflictException.class, () -> quoteService.rejectByCustomer(sent.token(), "muộn"));
    }

    @Test
    @DisplayName("Migration V129 seed khung toàn cầu 0/10 khi chưa có, không nới khung")
    void defaultGlobalPolicyIsSeeded() {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT rep_max_pct, manager_max_pct FROM crm_discount_policies
                WHERE country IS NULL AND plan_id IS NULL
                """);
        assertEquals(0, new BigDecimal("0.00").compareTo((BigDecimal) row.get("rep_max_pct")));
        assertEquals(0, new BigDecimal("10.00").compareTo((BigDecimal) row.get("manager_max_pct")));
    }

    @Test
    @DisplayName("Job hết hạn chạy 2 lần: lần 1 chuyển EXPIRED + audit, lần 2 không đổi gì")
    void expiryJob_isIdempotent() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);
        QuoteSendResult sent = quoteService.send(created.quote().id(), rep);
        assertNotNull(sent.token());
        jdbc.update("UPDATE crm_quotes SET valid_until = ? WHERE id = ?",
                LocalDate.now().minusDays(1), created.quote().id());

        int first = expiryJob.runLocked();
        int second = expiryJob.runLocked();

        assertTrue(first >= 1);
        assertEquals(0, second);
        assertEquals(CrmQuoteStatus.EXPIRED, reload(rep, created.quote().id()).getStatus());
        Long audits = jdbc.queryForObject("""
                SELECT count(*) FROM crm_audit_events
                WHERE action = 'QUOTE_EXPIRED' AND (detail::jsonb ->> 'quoteId')::int = ?
                """, Long.class, created.quote().id());
        assertEquals(1L, audits);
    }

    @Test
    @DisplayName("Số báo giá theo nước/năm: VN 0001/0002, SG 0001; hai request song song không trùng")
    void quoteNumbers_arePerCountryYearAndConcurrentSafe() throws Exception {
        User repVn = salesIn("VnRep", "VN", false);
        User repSg = salesIn("SgRep", "SG", false);
        int planId = plan();
        Integer vnDeal = dealIn(repVn, "VN");
        Integer sgDeal = dealIn(repSg, "SG");
        int year = LocalDate.now().getYear();

        QuoteDetail vn1 = create(repVn, vnDeal, planId, "0", 1);
        QuoteDetail vn2 = create(repVn, vnDeal, planId, "0", 1);
        QuoteDetail sg1 = create(repSg, sgDeal, planId, "0", 1);

        assertEquals("Q-VN-%d-0001".formatted(year), vn1.quote().quoteNo());
        assertEquals("Q-VN-%d-0002".formatted(year), vn2.quote().quoteNo());
        assertEquals("Q-SG-%d-0001".formatted(year), sg1.quote().quoteNo());

        // Hai transaction cùng chen vào một cặp nước/năm: FOR UPDATE phải xếp hàng, không cấp trùng số.
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<QuoteDetail> first = pool.submit(() -> {
                start.await();
                return create(repVn, vnDeal, planId, "0", 1);
            });
            Future<QuoteDetail> second = pool.submit(() -> {
                start.await();
                return create(repVn, vnDeal, planId, "0", 1);
            });
            start.countDown();
            List<String> numbers = List.of(first.get(15, TimeUnit.SECONDS).quote().quoteNo(),
                    second.get(15, TimeUnit.SECONDS).quote().quoteNo());
            assertEquals(2, new HashSet<>(numbers).size(), "hai quote song song không được trùng số");
            assertEquals(Set.of("Q-VN-%d-0003".formatted(year), "Q-VN-%d-0004".formatted(year)),
                    new HashSet<>(numbers));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Thiếu pháp nhân nước vẫn gửi được (06/11): báo giá SENT, PDF vẫn in được")
    void sendWithoutQuoteEntity_isAllowed() throws Exception {
        User rep = salesIn("SeRep", "SE", false);
        int planId = plan();
        Integer dealId = dealIn(rep, "SE");
        QuoteDetail created = create(rep, dealId, planId, "0", 1);
        quoteService.submit(created.quote().id(), rep);

        quoteService.send(created.quote().id(), rep);
        var sent = reload(rep, created.quote().id());
        assertEquals(CrmQuoteStatus.SENT, sent.getStatus());
        assertTrue(pdfText(quotePdfService.render(sent, "en")).contains("QUOTATION"));
        // Bản chụp luôn có tên người bán: không có thì PDF đọc lại cấu hình sống và đổi theo pháp nhân khai báo sau này.
        Object seller = sent.getDocumentSnapshot().get("seller");
        assertTrue(seller instanceof Map<?, ?> m && m.get("name") != null, "snapshot seller có tên: " + seller);
    }

    @Test
    @DisplayName("Kế toán đã xác nhận thu thì khách vẫn chấp nhận được báo giá trên deal đã WON (không 409), giá trị chốt không đổi")
    void customerAccepts_whenCommissionLocked_stillAccepted() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        jdbc.update("UPDATE crm_deals SET stage = 'WON', closed_at = now(), value = 500, won_value = 500 WHERE id = ?", dealId);
        jdbc.update("""
                INSERT INTO crm_commissions (deal_id, owner_user_id, country, currency, deal_kind, won_value, won_at, status,
                                             suggested_pct, final_pct, collected_amount, commission_amount)
                VALUES (?, ?, ?, 'USD', 'NEW', 500, now(), 'COLLECTED', 10, 10, 500, 50)
                """, dealId, rep.getId(), COUNTRY);
        QuoteDetail created = create(rep, dealId, planId, "0", 1);
        quoteService.submit(created.quote().id(), rep);
        QuoteSendResult sent = quoteService.send(created.quote().id(), rep);

        assertEquals(CrmQuoteStatus.ACCEPTED, quoteService.accept(sent.token()).status());
        assertEquals(0, new BigDecimal("500").compareTo(
                jdbc.queryForObject("SELECT value FROM crm_deals WHERE id = ?", BigDecimal.class, dealId)));
    }

    @Test
    @DisplayName("Header PDF chỉ có logo + chữ BÁO GIÁ; pháp nhân (tên, địa chỉ, MST) nằm ở chân trang")
    void pdfHeaderShowsLogoOnly_sellerInFooter() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "0", 1);
        quoteService.submit(created.quote().id(), rep);
        quoteService.send(created.quote().id(), rep);

        String html = quotePdfService.html(reload(rep, created.quote().id()), "vi");
        String header = html.substring(html.indexOf("<table class='head'>"), html.indexOf("<table class='meta'>"));
        assertTrue(header.contains("<img class='logo' src='data:image/png;base64,"), "header có logo nhúng sẵn");
        assertTrue(header.contains("BÁO GIÁ"));
        assertFalse(header.contains("MoovPark Test DK"), "tên pháp nhân không còn ở header");
        assertFalse(header.contains("Copenhagen"), "địa chỉ không còn ở header");
        String footer = html.substring(html.indexOf("<div class='foot'>"));
        assertTrue(footer.contains("MoovPark Test DK"));
        assertTrue(footer.contains("1 Test Street, Copenhagen"));
        assertTrue(footer.contains("MST: DK12345678"));
    }

    @Test
    @DisplayName("Hai request submit đồng thời: một thắng, một 409, không ghi đè trạng thái")
    void concurrentSubmit_onlyOneWins() throws Exception {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "0", "10");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<QuoteDetail> first = pool.submit(() -> {
                start.await();
                return quoteService.submit(created.quote().id(), rep);
            });
            Future<QuoteDetail> second = pool.submit(() -> {
                start.await();
                return quoteService.submit(created.quote().id(), rep);
            });
            start.countDown();

            int ok = 0;
            int conflict = 0;
            for (Future<QuoteDetail> future : List.of(first, second)) {
                try {
                    future.get(15, TimeUnit.SECONDS);
                    ok++;
                } catch (ExecutionException failure) {
                    if (failure.getCause() instanceof ConflictException) conflict++;
                    else throw failure;
                }
            }
            assertEquals(1, ok);
            assertEquals(1, conflict);
            assertEquals(CrmQuoteStatus.PENDING_L1, reload(rep, created.quote().id()).getStatus());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Admin duyệt L1 không được duyệt tiếp L2; admin khác duyệt L2 mới APPROVED")
    void l2RequiresDifferentApprover() {
        User rep = salesIn("SeRep", "SE", false);
        User admin1 = hq();
        User admin2 = hq();
        int planId = plan();
        policyIn("SE", admin1, planId, "0", "10");
        Integer dealId = dealIn(rep, "SE");
        QuoteDetail created = create(rep, dealId, planId, "15", 1);
        quoteService.submit(created.quote().id(), rep);

        QuoteDetail afterL1 = quoteService.approve(created.quote().id(), admin1, guard.scopeOf(admin1), "L1");
        assertEquals(CrmQuoteStatus.PENDING_L2, afterL1.quote().status());
        assertThrows(ForbiddenException.class, () -> quoteService.approve(
                created.quote().id(), admin1, guard.scopeOf(admin1), "L2 cùng người"));
        assertEquals(CrmQuoteStatus.APPROVED,
                quoteService.approve(created.quote().id(), admin2, guard.scopeOf(admin2), "L2").quote().status());
    }

    @Test
    @DisplayName("Hai request đầu tiên cho nước/năm mới vẫn nhận 0001/0002, không đè counter")
    void counterFirstRequestsRace_isSafe() throws Exception {
        User rep = salesIn("FiRep", "FI", false);
        int planId = plan();
        Integer dealId = dealIn(rep, "FI");
        int year = LocalDate.now().getYear();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<QuoteDetail> first = pool.submit(() -> {
                start.await();
                return create(rep, dealId, planId, "0", 1);
            });
            Future<QuoteDetail> second = pool.submit(() -> {
                start.await();
                return create(rep, dealId, planId, "0", 1);
            });
            start.countDown();
            Set<String> numbers = new HashSet<>(List.of(
                    first.get(15, TimeUnit.SECONDS).quote().quoteNo(),
                    second.get(15, TimeUnit.SECONDS).quote().quoteNo()));
            assertEquals(Set.of("Q-FI-%d-0001".formatted(year), "Q-FI-%d-0002".formatted(year)), numbers);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Hai request cùng clientRequestId đồng thời chỉ tạo một báo giá")
    void clientRequestIdConcurrent_isIdempotent() throws Exception {
        User rep = salesIn("AtRep", "AT", false);
        int planId = plan();
        Integer dealId = dealIn(rep, "AT");
        String requestId = "race-" + uid();
        CreateQuote canonical = new CreateQuote(dealId, LocalDate.now().plusDays(30), BigDecimal.ZERO, null,
                requestId, List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1)));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<CrmQuoteService.CreateResult> first = pool.submit(() -> {
                start.await();
                return quoteService.createOrReplay(guard.requireDeal(dealId, rep), canonical, rep.getId());
            });
            Future<CrmQuoteService.CreateResult> second = pool.submit(() -> {
                start.await();
                return quoteService.createOrReplay(guard.requireDeal(dealId, rep), canonical, rep.getId());
            });
            start.countDown();
            var result1 = first.get(15, TimeUnit.SECONDS);
            var result2 = second.get(15, TimeUnit.SECONDS);
            assertEquals(result1.detail().quote().id(), result2.detail().quote().id());
            assertEquals(1, (result1.created() ? 1 : 0) + (result2.created() ? 1 : 0));
            Long rows = jdbc.queryForObject("SELECT count(*) FROM crm_quotes WHERE client_request_id = ?",
                    Long.class, requestId);
            assertEquals(1L, rows);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Tạo lại cùng clientRequestId trả báo giá cũ, không tiêu thêm số")
    void create_isIdempotentByClientRequestId() {
        User rep = sales("Rep", false);
        int planId = plan();
        Integer dealId = deal(rep);
        String requestId = "req-" + uid();
        CreateQuote request = new CreateQuote(dealId, LocalDate.now().plusDays(30), BigDecimal.ZERO, "note",
                requestId, List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1)));

        QuoteDetail first = quoteService.create(guard.requireDeal(dealId, rep), request, rep.getId());
        QuoteDetail second = quoteService.create(guard.requireDeal(dealId, rep), request, rep.getId());

        assertEquals(first.quote().id(), second.quote().id());
        assertEquals(first.quote().quoteNo(), second.quote().quoteNo());
        Long rows = jdbc.queryForObject("SELECT count(*) FROM crm_quotes WHERE client_request_id = ?",
                Long.class, requestId);
        assertEquals(1L, rows);
    }

    @Test
    @DisplayName("PDF báo giá đã gửi đọc snapshot khách: đổi tên account sau gửi không đổi bản PDF")
    void pdfUsesCustomerSnapshotAfterSend() throws Exception {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);
        quoteService.send(created.quote().id(), rep);

        String oldName = jdbc.queryForObject("""
                SELECT a.name FROM crm_accounts a JOIN crm_deals d ON d.account_id = a.id WHERE d.id = ?
                """, String.class, dealId);
        jdbc.update("""
                UPDATE crm_accounts SET name = 'Renamed after send'
                WHERE id = (SELECT account_id FROM crm_deals WHERE id = ?)
                """, dealId);

        String text = pdfText(quotePdfService.render(reload(rep, created.quote().id()), "en"));
        assertTrue(text.contains(oldName));
        assertFalse(text.contains("Renamed after send"));
    }

    @Test
    @DisplayName("VND lưu đơn vị đồng, không bị chia 100 như USD cent")
    void vndTotalsUseWholeCurrencyUnits() {
        User rep = salesIn("VnRep", "VN", false);
        int planId = plan(10_000_000L, 0);
        Integer dealId = dealIn(rep, "VN");
        QuoteDetail created = create(rep, dealId, planId, "5", 2);

        assertEquals(0, new BigDecimal("10000000.00").compareTo(created.lines().get(0).unitPrice()));
        assertEquals(0, new BigDecimal("20000000.00").compareTo(created.quote().subtotal()));
        assertEquals(0, new BigDecimal("19000000.00").compareTo(created.quote().total()));
    }

    @Test
    @DisplayName("Job hết hạn không quét báo giá APPROVED chưa gửi")
    void expiryJob_ignoresApprovedQuotes() {
        User rep = sales("Rep", false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        quoteService.submit(created.quote().id(), rep);
        jdbc.update("UPDATE crm_quotes SET valid_until = ? WHERE id = ?",
                LocalDate.now().minusDays(1), created.quote().id());

        expiryJob.runLocked();

        assertEquals(CrmQuoteStatus.APPROVED, reload(rep, created.quote().id()).getStatus());
    }

    @Test
    @DisplayName("Job hết hạn xử lý nhiều hơn một lô 500, lần chạy sau không còn gì")
    void expiryJob_processesMoreThanOneBatch() {
        User rep = sales("Rep", false);
        Integer dealId = deal(rep);
        String batch = "QBATCH-" + uid().toUpperCase();
        jdbc.update("""
                INSERT INTO crm_quotes (deal_id, quote_no, quote_year, country, currency, discount_pct, subtotal, total,
                    valid_until, pricing_snapshot, status, sent_at)
                SELECT ?, ? || '-' || g, 2026, 'DK', 'USD', 0, 0, 0, ?, '{}'::jsonb, 'SENT', now()
                FROM generate_series(1, 501) g
                """, dealId, batch, LocalDate.now().minusDays(1));

        int first = expiryJob.runLocked();
        int second = expiryJob.runLocked();

        assertTrue(first >= 501);
        assertEquals(0, second);
        Long left = jdbc.queryForObject("""
                SELECT count(*) FROM crm_quotes WHERE quote_no LIKE ? AND status = 'SENT'
                """, Long.class, batch + "-%");
        assertEquals(0L, left);
    }

    @Test
    @DisplayName("Từ chối L1 và L2 ghi approval đúng cấp, quote REJECTED")
    void rejectAtL1AndL2() {
        User rep = sales("Rep", false);
        User manager = sales("Manager", true);
        User admin = hq();
        int planId = plan();
        policy(admin, planId, "0", "10");
        Integer dealId = deal(rep);

        QuoteDetail l1 = create(rep, dealId, planId, "15", 1);
        quoteService.submit(l1.quote().id(), rep);
        QuoteDetail rejectedL1 = quoteService.reject(l1.quote().id(), manager, guard.scopeOf(manager), "Giá quá thấp");
        assertEquals(CrmQuoteStatus.REJECTED, rejectedL1.quote().status());
        assertTrue(rejectedL1.approvals().stream().anyMatch(a ->
                a.level() == CrmQuoteApprovalLevel.L1 && a.decision() == CrmQuoteApprovalDecision.REJECTED));

        QuoteDetail l2 = create(rep, dealId, planId, "15", 1);
        quoteService.submit(l2.quote().id(), rep);
        quoteService.approve(l2.quote().id(), manager, guard.scopeOf(manager), "L1 ok");
        QuoteDetail rejectedL2 = quoteService.reject(l2.quote().id(), admin, guard.scopeOf(admin), "HQ không duyệt");
        assertEquals(CrmQuoteStatus.REJECTED, rejectedL2.quote().status());
        assertTrue(rejectedL2.approvals().stream().anyMatch(a ->
                a.level() == CrmQuoteApprovalLevel.L2 && a.decision() == CrmQuoteApprovalDecision.REJECTED));
    }

    @Test
    @DisplayName("Deal có báo giá không xoá được (RESTRICT), báo giá đã phát hành không bị cascade")
    void dealWithQuoteCannotBeDeleted() {
        User rep = sales("Rep", false);
        int planId = plan();
        Integer dealId = deal(rep);
        create(rep, dealId, planId, "0", 1);

        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("DELETE FROM crm_deals WHERE id = ?", dealId));
    }

    @Test
    @DisplayName("Rollback sau khi cấp số không tiêu số: lần tạo hợp lệ kế tiếp vẫn 0001")
    void counterRollbackDoesNotConsumeNumber() {
        User rep = salesIn("PlRep", "PL", false);
        int planId = plan();
        Integer dealId = dealIn(rep, "PL");
        int year = LocalDate.now().getYear();
        var deal = guard.requireDeal(dealId, rep);
        var lines = List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1));

        assertThrows(BusinessException.class, () -> quoteService.create(deal,
                new CreateQuote(dealId, LocalDate.now().plusDays(30), BigDecimal.ZERO, "x".repeat(1001), lines),
                rep.getId()));

        QuoteDetail created = quoteService.create(deal,
                new CreateQuote(dealId, LocalDate.now().plusDays(30), BigDecimal.ZERO, lines), rep.getId());
        assertEquals("Q-PL-%d-0001".formatted(year), created.quote().quoteNo());
    }

    @Test
    @DisplayName("Expected revision: hai người sửa cùng bản DRAFT, người sau bị 409")
    void updateRejectsStaleRevision() {
        User rep = sales("Rep", false);
        int planId = plan();
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "0", 1);

        QuoteDetail updated = quoteService.update(
                created.quote().id(),
                new UpdateQuote(LocalDate.now().plusDays(30), new BigDecimal("2"), "sửa 1", 1,
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))),
                rep.getId(), CrmScope.global(rep.getId()));
        Long revision = jdbc.queryForObject("SELECT revision FROM crm_quotes WHERE id = ?", Long.class,
                updated.quote().id());
        assertEquals(2L, revision);

        assertThrows(ConflictException.class, () -> quoteService.update(
                created.quote().id(),
                new UpdateQuote(LocalDate.now().plusDays(30), new BigDecimal("3"), "sửa 2", 1,
                        List.of(new QuoteLineInput(planId, CrmBillingCycle.MONTHLY, 1))),
                rep.getId(), CrmScope.global(rep.getId())));
    }

    @Test
    @DisplayName("Lọc country/createdBy/q đúng scope; QuoteView có tên deal/account/contact")
    void listFiltersAndQuoteNames() {
        User repDk = sales("Rep", false);
        User repSe = salesIn("SeRep2", "SE", false);
        int planId = plan();
        Integer dealDk = deal(repDk);
        Integer dealSe = dealIn(repSe, "SE");
        String suffix = uid();
        Integer contactId = contactService.create(new CreateContact("qname-" + suffix + "@example.com",
                "Contact Center " + suffix, "Contact " + suffix, null, null, "DK", "test")).id();
        jdbc.update("UPDATE crm_deals SET primary_contact_id = ? WHERE id = ?", contactId, dealDk);

        QuoteDetail dk = create(repDk, dealDk, planId, "0", 1);
        create(repSe, dealSe, planId, "0", 1);
        String accountDk = jdbc.queryForObject("""
                SELECT a.name FROM crm_accounts a JOIN crm_deals d ON d.account_id = a.id WHERE d.id = ?
                """, String.class, dealDk);
        String accountSe = jdbc.queryForObject("""
                SELECT a.name FROM crm_accounts a JOIN crm_deals d ON d.account_id = a.id WHERE d.id = ?
                """, String.class, dealSe);

        QuoteDetail detail = quoteService.detail(reload(repDk, dk.quote().id()), guard.scopeOf(repDk));
        assertEquals(accountDk, detail.quote().accountName());
        assertEquals("Contact " + suffix, detail.quote().contactName());
        assertEquals("Deal #" + dealDk, detail.quote().dealName());

        var byCountry = quoteService.list(guard.scopeOf(repDk), null, null, "DK", repDk.getId(), accountDk, 0, 100);
        var listed = byCountry.items().stream().filter(q -> q.id().equals(dk.quote().id())).findFirst().orElseThrow();
        assertEquals(1, byCountry.total());
        assertEquals(accountDk, listed.accountName());
        assertEquals("Contact " + suffix, listed.contactName());
        assertEquals("Deal #" + dealDk, listed.dealName());
        assertTrue(byCountry.items().stream().allMatch(q -> "DK".equals(q.country())));
        assertEquals(1, quoteService.list(guard.scopeOf(repDk), null, null, null, null,
                "Deal #" + dealDk, 0, 100).total());
        assertEquals(0, quoteService.list(guard.scopeOf(repDk), null, null, null, null, accountSe, 0, 100)
                .total(), "q không được thấy account ngoài scope");
        assertEquals(0, quoteService.list(guard.scopeOf(repDk), null, null, null, repSe.getId(), accountDk, 0, 100)
                .total(), "createdBy lọc đúng người tạo trong scope");
    }

    @Test
    @DisplayName("pendingQuotes trong summary đếm PENDING_L1/L2 theo scope")
    void summaryPendingQuotesUsesScope() {
        User repDk = sales("Rep", false);
        User repSe = salesIn("SeRep3", "SE", false);
        int planId = plan();
        policy(hq(), planId, "0", "10");
        Integer dealDk = deal(repDk);
        QuoteDetail pending = create(repDk, dealDk, planId, "15", 1);
        quoteService.submit(pending.quote().id(), repDk);

        assertTrue(agendaService.summary(repDk, guard.scopeOf(repDk)).pendingQuotes() >= 1);
        assertEquals(0, agendaService.summary(repSe, guard.scopeOf(repSe)).pendingQuotes());
    }

    @Test
    @DisplayName("plan-options trả cả THÁNG/NĂM theo tiền tệ nước")
    void planOptionsReturnBothCyclesInCountryCurrency() {
        int planId = plan(10_000_000L, 20_000L);

        var vn = quoteService.planOptions("VN").stream().filter(o -> o.planId().equals(planId)).toList();
        assertEquals(2, vn.size());
        assertEquals(0, new BigDecimal("10000000.00").compareTo(
                vn.stream().filter(o -> o.billingCycle() == CrmBillingCycle.MONTHLY).findFirst().orElseThrow().unitPrice()));
        assertEquals(0, new BigDecimal("120000000.00").compareTo(
                vn.stream().filter(o -> o.billingCycle() == CrmBillingCycle.YEARLY).findFirst().orElseThrow().unitPrice()));
        assertEquals("VND", vn.get(0).currency());

        var us = quoteService.planOptions("US").stream().filter(o -> o.planId().equals(planId)).toList();
        assertEquals(0, new BigDecimal("200.00").compareTo(
                us.stream().filter(o -> o.billingCycle() == CrmBillingCycle.MONTHLY).findFirst().orElseThrow().unitPrice()));
        assertEquals(0, new BigDecimal("2400.00").compareTo(
                us.stream().filter(o -> o.billingCycle() == CrmBillingCycle.YEARLY).findFirst().orElseThrow().unitPrice()));
        assertEquals("USD", us.get(0).currency());
    }

    @Test
    @DisplayName("Báo giá ngoài phạm vi trả 404 và không lọt vào danh sách")
    void quoteOutsideScope_isNotFound() {
        User rep = sales("Rep", false);
        User other = user("Other", UserRole.SYSTEM_SALES);
        territory(other, "SE", UserRole.SYSTEM_SALES, false);
        int planId = plan();
        policy(hq(), planId, "10", "20");
        Integer dealId = deal(rep);
        QuoteDetail created = create(rep, dealId, planId, "5", 1);
        assertNotNull(created.quote().id());

        assertThrows(ResourceNotFoundException.class, () -> guard.requireQuote(created.quote().id(), other));
        assertTrue(quoteService.list(guard.scopeOf(other), null, null, null, null, null, 0, 100).items().stream()
                .noneMatch(q -> q.id().equals(created.quote().id())));
    }
}
