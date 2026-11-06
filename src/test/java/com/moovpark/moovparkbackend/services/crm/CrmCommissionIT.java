package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.ChangePercent;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.Collect;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.Filter;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.Pay;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.PolicyInput;
import com.moovpark.moovparkbackend.services.crm.CrmCommissionService.Row;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hoa hồng sales theo tiền đã thu.
 *
 * <p>Nước NO và FI chỉ test này dùng. Bảng % và dữ liệu tạo ra bị xoá sau mỗi test vì DB test dùng chung giữa các lớp;
 * assert theo id vừa tạo, không theo số dòng toàn bảng.</p>
 */
@SpringBootTest(properties = {"app.crm.commission.enabled=true", "app.accounting.scope-enabled=true",
        "app.crm.scope-enabled=true", "app.crm.leads.enabled=false"})
@ActiveProfiles("test")
class CrmCommissionIT extends CrmScopeTestSupport {

    private static final String NO = "NO";
    private static final String FI = "FI";

    @Autowired CrmCommissionService commissions;
    @Autowired CrmDealService dealService;

    private final List<Integer> policyIds = new ArrayList<>();

    @AfterEach
    void cleanPolicies() {
        policyIds.forEach(id -> jdbc.update("DELETE FROM crm_commission_policies WHERE id = ?", id));
        policyIds.clear();
    }

    // ───────────────────────── dữ liệu ─────────────────────────

    private User sales(String name, String country, boolean manager) {
        User u = user(name, UserRole.SYSTEM_SALES);
        territory(u, country, UserRole.SYSTEM_SALES, manager);
        return u;
    }

    private User accountant(String country) {
        User u = user("Kế toán " + country, UserRole.SYSTEM_ACCOUNTANT);
        territory(u, country, UserRole.SYSTEM_ACCOUNTANT, false);
        return u;
    }

    private User admin() {
        return user("HQ", UserRole.SYSTEM_ADMIN);
    }

    private void policy(User admin, String country, Integer userId, String kind, String pct) {
        policyIds.add(commissions.savePolicy(admin, new PolicyInput(country, userId, kind, new BigDecimal(pct),
                LocalDate.of(2000, 1, 1))).id());
    }

    private record Fixture(Integer dealId, Integer accountId, Integer partnerId) {
    }

    /** Trung tâm (account nối với một partner để có hoá đơn) và một deal NEW. */
    private Fixture deal(User owner, String country) {
        String suffix = uid();
        Integer partnerId = jdbc.queryForObject(
                "INSERT INTO partners (name, partner_type, is_verified) VALUES (?, 'PARTNER', false) RETURNING id",
                Integer.class, "Commission Center " + suffix);
        Integer accountId = jdbc.queryForObject("""
                INSERT INTO crm_accounts (name, name_key, country, owner_user_id, partner_id)
                VALUES (?, ?, ?, ?, ?) RETURNING id
                """, Integer.class, "Commission Center " + suffix, "commission-center-" + suffix, country, owner.getId(), partnerId);
        Integer dealId = jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value) VALUES (?, ?, ?, 'USD', 0) RETURNING id
                """, Integer.class, accountId, owner.getId(), country);
        return new Fixture(dealId, accountId, partnerId);
    }

    private void won(Integer dealId, String value, User actor) {
        dealService.changeStage(dealId, new ChangeDealStage(CrmStage.WON, null, null, null, new BigDecimal(value)), actor.getId());
    }

    @Autowired com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository invoiceRepository;

    /** Qua entity để các cột NOT NULL có giá trị mặc định của ứng dụng. USD lưu theo cent như PayPal. */
    private Integer invoice(Integer partnerId, String status, long cents) {
        return invoiceRepository.save(com.moovpark.moovparkbackend.models.InvoiceSubscription.builder()
                .partnerId(partnerId).orderId("CM-" + uid()).email("x@test.local").totalAmount(BigDecimal.valueOf(cents))
                .currency("USD").paymentStatus(status).createdAt(java.time.LocalDateTime.now())
                .paymentDate(java.time.LocalDateTime.now()).build()).getId();
    }

    private Row commissionOf(User viewer, Integer dealId) {
        return commissions.list(viewer, new Filter(null, null, null, null, null), 0, 100).items().stream()
                .filter(r -> r.dealId().equals(dealId)).findFirst().orElseThrow();
    }

    private Set<Integer> visibleDeals(User viewer) {
        return commissions.list(viewer, new Filter(null, null, null, null, null), 0, 100).items().stream()
                .map(Row::dealId).collect(Collectors.toSet());
    }

    // ───────────────────────── tests ─────────────────────────

    @Test
    @DisplayName("WON tạo hoa hồng dự kiến theo % cụ thể nhất: (sales, nước) > nước > toàn cầu")
    void wonCreatesEstimated_withMostSpecificPolicy() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        User minh = sales("Minh", NO, false);
        policy(hq, null, null, "NEW", "5");
        policy(hq, NO, null, "NEW", "7");
        policy(hq, NO, lan.getId(), "NEW", "10");

        Fixture a = deal(lan, NO);
        won(a.dealId(), "1000", lan);
        Row ra = commissionOf(hq, a.dealId());
        assertEquals("ESTIMATED", ra.status());
        assertEquals(0, new BigDecimal("10").compareTo(ra.suggestedPct()));
        assertEquals(0, new BigDecimal("100.00").compareTo(ra.commissionAmount()));
        assertEquals(0, new BigDecimal("1000").compareTo(
                jdbc.queryForObject("SELECT won_value FROM crm_deals WHERE id = ?", BigDecimal.class, a.dealId())));

        Fixture b = deal(minh, NO);
        won(b.dealId(), "1000", minh);
        assertEquals(0, new BigDecimal("7").compareTo(commissionOf(hq, b.dealId()).suggestedPct()));
    }

    @Test
    @DisplayName("Deal mở lại trước khi duyệt → VOID; WON lại → dựng lại ESTIMATED. Đã duyệt thì chặn mở lại")
    void reopenVoids_rewonRebuilds_approvedBlocksReopen() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        Fixture f = deal(lan, NO);
        won(f.dealId(), "500", lan);

        dealService.changeStage(f.dealId(), new ChangeDealStage(CrmStage.DEMO, null, null, null, null), lan.getId());
        assertEquals("VOID", commissions.list(hq, new Filter("VOID", null, null, null, null), 0, 100).items().stream()
                .filter(r -> r.dealId().equals(f.dealId())).findFirst().orElseThrow().status());

        won(f.dealId(), "600", lan);
        Row row = commissionOf(hq, f.dealId());
        assertEquals("ESTIMATED", row.status());
        assertEquals(0, new BigDecimal("600").compareTo(row.wonValue()));

        commissions.collect(hq, row.id(), new Collect(List.of(), new BigDecimal("600"), "Chuyển khoản 06/11"));
        commissions.approve(hq, row.id());
        assertThrows(ConflictException.class, () -> dealService.changeStage(f.dealId(),
                new ChangeDealStage(CrmStage.DEMO, null, null, null, null), lan.getId()));
        assertEquals("WON", jdbc.queryForObject("SELECT stage FROM crm_deals WHERE id = ?", String.class, f.dealId()));
    }

    @Test
    @DisplayName("Thu theo hoá đơn: USD lưu cent được đổi về đô-la; hoá đơn chưa thanh toán bị từ chối; một hoá đơn chỉ dùng một lần")
    void collectFromInvoices() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        policy(hq, NO, null, "NEW", "10");
        Fixture f = deal(lan, NO);
        won(f.dealId(), "1000", lan);
        Integer paid = invoice(f.partnerId(), "PAID", 50_000);
        Integer pending = invoice(f.partnerId(), "PENDING", 10_000);
        Row row = commissionOf(hq, f.dealId());

        assertTrue(commissions.invoiceCandidates(hq, row.id()).stream().anyMatch(c -> c.invoiceId().equals(paid)));
        assertFalse(commissions.invoiceCandidates(hq, row.id()).stream().anyMatch(c -> c.invoiceId().equals(pending)));
        assertThrows(BusinessException.class, () -> commissions.collect(hq, row.id(), new Collect(List.of(pending), null, null)));

        Row collected = commissions.collect(hq, row.id(), new Collect(List.of(paid), null, null));
        assertEquals("COLLECTED", collected.status());
        assertEquals(0, new BigDecimal("500.00").compareTo(collected.collectedAmount()));
        assertEquals(0, new BigDecimal("50.00").compareTo(collected.commissionAmount()));

        // Deal thứ hai cùng trung tâm không lấy lại được hoá đơn đã dùng.
        Integer second = jdbc.queryForObject("""
                INSERT INTO crm_deals (account_id, owner_user_id, country, currency, value) VALUES (?, ?, ?, 'USD', 0) RETURNING id
                """, Integer.class, f.accountId(), lan.getId(), NO);
        won(second, "200", lan);
        Row other = commissionOf(hq, second);
        assertThrows(ConflictException.class, () -> commissions.collect(hq, other.id(), new Collect(List.of(paid), null, null)));
    }

    @Test
    @DisplayName("Sửa % bắt buộc lý do; không tự duyệt của mình; đã chi cần số chứng từ; khoá giá trị chốt sau khi thu")
    void percentApprovePayRules() {
        User hq = admin();
        User otherHq = admin();
        Fixture f = deal(hq, NO);
        won(f.dealId(), "1000", hq);
        Row row = commissionOf(hq, f.dealId());

        assertThrows(BusinessException.class, () -> commissions.changePercent(hq, row.id(), new ChangePercent(new BigDecimal("12"), " ")));
        assertThrows(BusinessException.class, () -> commissions.changePercent(hq, row.id(), new ChangePercent(new BigDecimal("101"), "x")));
        Row changed = commissions.changePercent(hq, row.id(), new ChangePercent(new BigDecimal("12.5"), "Deal chiến lược"));
        assertEquals(0, new BigDecimal("125.00").compareTo(changed.commissionAmount()));

        assertThrows(ConflictException.class, () -> commissions.approve(hq, row.id()), "chưa thu thì chưa duyệt");
        commissions.collect(hq, row.id(), new Collect(null, new BigDecimal("800"), "Tiền mặt"));
        assertEquals(0, new BigDecimal("100.00").compareTo(commissions.get(hq, row.id()).commissionAmount()));

        // Kế toán đã xác nhận thu: đổi giá trị chốt bị chặn, cả lần sửa bị huỷ.
        assertThrows(ConflictException.class, () -> dealService.update(
                dealRepositoryFind(f.dealId()), new UpdateDeal(new BigDecimal("2000"), null, false)));

        assertThrows(ForbiddenException.class, () -> commissions.approve(hq, row.id()), "không tự duyệt");
        commissions.approve(otherHq, row.id());
        assertThrows(BusinessException.class, () -> commissions.pay(otherHq, row.id(), new Pay(" ")));
        Row paid = commissions.pay(otherHq, row.id(), new Pay("PC-001"));
        assertEquals("PAID", paid.status());
        assertEquals("PC-001", paid.paidRef());
    }

    @Autowired com.moovpark.moovparkbackend.repositories.CrmDealRepository dealRepository;

    private com.moovpark.moovparkbackend.models.CrmDeal dealRepositoryFind(Integer id) {
        return dealRepository.findById(id).orElseThrow();
    }

    @Test
    @DisplayName("Phạm vi: sales thấy của mình, giám đốc thấy cả nước, kế toán theo vùng; ngoài vùng là 404")
    void visibilityAndScope() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        User minh = sales("Minh", NO, false);
        User boss = sales("Giám đốc NO", NO, true);
        User finSales = sales("Fin", FI, false);
        User accNo = accountant(NO);

        Fixture a = deal(lan, NO);
        Fixture b = deal(minh, NO);
        Fixture c = deal(finSales, FI);
        won(a.dealId(), "100", lan);
        won(b.dealId(), "100", minh);
        won(c.dealId(), "100", finSales);

        assertTrue(visibleDeals(lan).contains(a.dealId()));
        assertFalse(visibleDeals(lan).contains(b.dealId()));
        assertTrue(visibleDeals(boss).containsAll(Set.of(a.dealId(), b.dealId())));
        assertFalse(visibleDeals(boss).contains(c.dealId()));
        assertTrue(visibleDeals(accNo).containsAll(Set.of(a.dealId(), b.dealId())));
        assertFalse(visibleDeals(accNo).contains(c.dealId()));

        Integer finId = commissionOf(hq, c.dealId()).id();
        assertThrows(ResourceNotFoundException.class, () -> commissions.get(accNo, finId));
        assertThrows(ResourceNotFoundException.class, () -> commissions.collect(accNo, finId, new Collect(null, BigDecimal.TEN, "x")));

        Integer lanId = commissionOf(hq, a.dealId()).id();
        assertThrows(ForbiddenException.class, () -> commissions.collect(boss, lanId, new Collect(null, BigDecimal.TEN, "x")),
                "giám đốc sales chỉ xem");
        assertEquals("COLLECTED", commissions.collect(accNo, lanId, new Collect(null, BigDecimal.TEN, "x")).status());
    }

    @Test
    @DisplayName("Giá trị chốt (won_value) không đổi khi sửa giá trị deal sau WON; sửa tới khi kế toán xác nhận thu thì bị chặn")
    void wonValueIsFrozen() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        Fixture f = deal(lan, NO);
        won(f.dealId(), "1000", lan);
        dealService.update(dealRepositoryFind(f.dealId()), new UpdateDeal(new BigDecimal("2000"), null, false));
        assertEquals(0, new BigDecimal("1000").compareTo(
                jdbc.queryForObject("SELECT won_value FROM crm_deals WHERE id = ?", BigDecimal.class, f.dealId())));
        assertEquals(0, new BigDecimal("1000").compareTo(commissionOf(hq, f.dealId()).wonValue()));
        assertTrue(commissions.isValueLocked(f.dealId()) == false);
        commissions.collect(hq, commissionOf(hq, f.dealId()).id(), new Collect(null, new BigDecimal("900"), "Tiền mặt"));
        assertTrue(commissions.isValueLocked(f.dealId()));
    }

    @Test
    @DisplayName("Deal sinh từ đường cũ (đổi giai đoạn khách) của trung tâm đã từng chốt là gia hạn, hoa hồng tra mức RENEWAL")
    void legacyStagePathUsesRenewalKind() {
        User hq = admin();
        User lan = sales("Lan", NO, false);
        policy(hq, NO, null, "NEW", "5");
        policy(hq, NO, null, "RENEWAL", "2");
        Fixture f = deal(lan, NO);
        won(f.dealId(), "100", lan);
        // Nước GDPR (NO) bắt buộc cơ sở pháp lý khi tạo khách; khách chỉ là cái móc, nước của deal lấy từ trung tâm.
        Integer contactId = contact("legacy-" + uid(), "VN", null, lan.getId());
        jdbc.update("UPDATE crm_contacts SET account_id = ? WHERE id = ?", f.accountId(), contactId);

        dealService.syncStageFromContact(contactRepository.findById(contactId).orElseThrow(), CrmStage.WON, null, lan.getId());

        Integer second = jdbc.queryForObject("SELECT id FROM crm_deals WHERE primary_contact_id = ?", Integer.class, contactId);
        assertEquals("RENEWAL", jdbc.queryForObject("SELECT deal_kind FROM crm_deals WHERE id = ?", String.class, second));
        assertEquals(0, new BigDecimal("2").compareTo(commissionOf(hq, second).suggestedPct()));
    }

    @Test
    @DisplayName("Tổng tách theo tiền tệ và bỏ dòng VOID")
    void totalsPerCurrency() {
        User lan = sales("Lan", NO, false);
        Fixture f = deal(lan, NO);
        won(f.dealId(), "300", lan);
        var totals = commissions.totals(lan, new Filter(null, null, null, null, null));
        assertEquals(1, totals.size());
        assertEquals("USD", totals.get(0).currency());
        assertEquals(0, new BigDecimal("300").compareTo(totals.get(0).wonValue()));
    }
}
