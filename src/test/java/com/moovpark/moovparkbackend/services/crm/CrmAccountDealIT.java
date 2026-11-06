package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Account + Deal (Phase B): gom khách về trung tâm, shim giai đoạn khách ↔ deal, vòng đời, phạm vi dữ liệu, backfill.
 * Dùng tên trung tâm có hậu tố ngẫu nhiên để không gom nhầm với dữ liệu của test khác trong DB dùng chung.
 */
class CrmAccountDealIT extends CrmScopeTestSupport {

    @Autowired CrmAccountRepository accountRepository;
    @Autowired CrmDealRepository dealRepository;
    @Autowired CrmDealService dealService;
    @Autowired CrmAccountDetailService accountDetailService;
    @Autowired CrmAccountBackfill backfill;
    @Autowired CrmGdprService gdprService;

    @Autowired org.springframework.transaction.PlatformTransactionManager txManager;

    /** {@code raiseLifecycle} là UPDATE có mục tiêu nên cần transaction của người gọi (trong app là service @Transactional). */
    private void raise(Integer id, CrmLifecycle to, java.util.Collection<CrmLifecycle> below) {
        new org.springframework.transaction.support.TransactionTemplate(txManager)
                .executeWithoutResult(s -> contactRepository.raiseLifecycle(id, to, below));
    }

    private Integer newContact(String center, String country, String name) {
        return contactService.create(new CreateContact("ad-" + uid() + "@example.com", center, name, null, null, country, "test")).id();
    }

    private Integer accountOf(Integer contactId) {
        return contactRepository.findById(contactId).orElseThrow().getAccountId();
    }

    @Test
    @DisplayName("Khách cùng tên trung tâm (bỏ dấu, khác hoa thường) và cùng nước vào một account; khác nước hoặc không tên thì tách")
    void contactsGroupByFoldedNameAndCountry() {
        String suffix = uid();
        Integer a = newContact("Trung tâm Sao Mai " + suffix, "VN", "Lan");
        Integer b = newContact("  TRUNG TAM sao mai " + suffix + " ", "VN", "Hà");
        Integer otherCountry = newContact("Trung tâm Sao Mai " + suffix, "SG", "Tan");
        Integer noName1 = newContact(null, "VN", "Một");
        Integer noName2 = newContact(null, "VN", "Hai");

        assertNotNull(accountOf(a));
        assertEquals(accountOf(a), accountOf(b));
        assertNotEquals(accountOf(a), accountOf(otherCountry));
        assertNotNull(accountOf(noName1));
        assertNotEquals(accountOf(noName1), accountOf(noName2), "không tên trung tâm thì không gom với ai");
        assertEquals("Một", accountRepository.findById(accountOf(noName1)).orElseThrow().getName());
    }

    @Test
    @DisplayName("Shim: đổi giai đoạn khách tạo/cập nhật deal chính; mở lại sau khi mất tạo deal mới")
    void contactStageChangeDrivesPrimaryDeal() {
        Integer id = newContact("TT shim " + uid(), "VN", "Lan");
        Integer accountId = accountOf(id);
        assertTrue(dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId).isEmpty(), "khách NEW chưa có deal");

        contactService.changeStage(id, new ChangeStage(CrmStage.DEMO, null, null), null);
        var deals = dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
        assertEquals(1, deals.size());
        assertEquals(CrmStage.DEMO, deals.get(0).getStage());
        assertEquals("VND", deals.get(0).getCurrency());
        assertEquals(id, deals.get(0).getPrimaryContactId());

        contactService.changeStage(id, new ChangeStage(CrmStage.PROPOSAL, null, null), null);
        deals = dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
        assertEquals(1, deals.size(), "vẫn là cùng một deal");
        assertEquals(CrmStage.PROPOSAL, deals.get(0).getStage());

        contactService.changeStage(id, new ChangeStage(CrmStage.LOST, "Chọn đối thủ", null), null);
        var lost = dealRepository.findById(deals.get(0).getId()).orElseThrow();
        assertEquals(CrmStage.LOST, lost.getStage());
        assertEquals("OTHER", lost.getLostReasonCode());
        assertEquals("Chọn đối thủ", lost.getLostNote());
        assertNotNull(lost.getClosedAt());

        contactService.changeStage(id, new ChangeStage(CrmStage.CONTACTED, null, null), null);
        assertEquals(2, dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId).size(), "mở lại = deal mới");
    }

    @Test
    @DisplayName("Deal API: LOST cần mã lý do hợp lệ, 409 khi expectedStage lệch, WON làm cả trung tâm thành CUSTOMER, giai đoạn sao lên khách")
    void dealStageRulesAndMirror() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String suffix = uid();
        Integer c1 = newContact("TT deal " + suffix, "VN", "Lan");
        Integer c2 = newContact("TT deal " + suffix, "VN", "Hà");
        CrmAccount account = accountRepository.findById(accountOf(c1)).orElseThrow();

        var created = dealService.create(account, new CreateDeal(c1, rep.getId(), new BigDecimal("1500000"), null, null), rep.getId(), CrmScope.global(null));
        Integer dealId = created.deal().id();
        assertEquals(CrmStage.NEW, created.deal().stage());
        assertEquals("VND", created.deal().currency());
        assertEquals(CrmLifecycle.SQL, contactRepository.findById(c1).orElseThrow().getLifecycle(), "tạo deal = SQL");
        assertEquals(0, new BigDecimal("1500000").compareTo(contactRepository.findById(c1).orElseThrow().getExpectedValue()),
                "giá trị deal sao lên khách");

        assertThrows(BusinessException.class, () -> dealService.changeStage(dealId,
                new ChangeDealStage(CrmStage.LOST, null, null, null), rep.getId()));
        assertThrows(BusinessException.class, () -> dealService.changeStage(dealId,
                new ChangeDealStage(CrmStage.LOST, "KHONG_CO_MA_NAY", null, null), rep.getId()));
        assertThrows(ConflictException.class, () -> dealService.changeStage(dealId,
                new ChangeDealStage(CrmStage.DEMO, null, null, CrmStage.PROPOSAL), rep.getId()), "client thấy PROPOSAL nhưng deal đang NEW");

        dealService.changeStage(dealId, new ChangeDealStage(CrmStage.DEMO, null, null, CrmStage.NEW), rep.getId());
        assertEquals(CrmStage.DEMO, contactRepository.findById(c1).orElseThrow().getStage());

        var won = dealService.changeStage(dealId, new ChangeDealStage(CrmStage.WON, null, null, null), rep.getId());
        assertNotNull(won.deal().closedAt());
        assertEquals(3, won.history().size(), "lịch sử: tạo (NEW), NEW→DEMO, DEMO→WON");
        assertEquals(CrmLifecycle.CUSTOMER, contactRepository.findById(c1).orElseThrow().getLifecycle());
        assertEquals(CrmLifecycle.CUSTOMER, contactRepository.findById(c2).orElseThrow().getLifecycle(), "cả trung tâm");

        var lostDeal = dealService.create(account, new CreateDeal(c2, null, null, null, null), rep.getId(), CrmScope.global(null));
        var lost = dealService.changeStage(lostDeal.deal().id(),
                new ChangeDealStage(CrmStage.LOST, "price", "Quá đắt", null), rep.getId());
        assertEquals("PRICE", lost.deal().lostReasonCode());
        assertEquals("Quá đắt", contactRepository.findById(c2).orElseThrow().getLostReason());
    }

    @Test
    @DisplayName("Tiền tệ theo nước: SG tính USD")
    void currencyFollowsCountry() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer c = newContact("TT sg " + uid(), "SG", "Tan");
        CrmAccount account = accountRepository.findById(accountOf(c)).orElseThrow();
        assertEquals("USD", dealService.create(account, new CreateDeal(c, rep.getId(), null, null, null), rep.getId(), CrmScope.global(null)).deal().currency());
    }

    @Test
    @DisplayName("Người liên hệ chính phải thuộc trung tâm; người phụ trách phải là sales/admin")
    void createDealValidatesReferences() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        User marketer = user("MKT", UserRole.SYSTEM_MARKETING);
        Integer mine = newContact("TT a " + uid(), "VN", "Lan");
        Integer foreign = newContact("TT b " + uid(), "VN", "Hà");
        CrmAccount account = accountRepository.findById(accountOf(mine)).orElseThrow();

        assertThrows(BusinessException.class, () -> dealService.create(account, new CreateDeal(foreign, null, null, null, null), rep.getId(), CrmScope.global(null)));
        assertThrows(BusinessException.class, () -> dealService.create(account, new CreateDeal(mine, marketer.getId(), null, null, null), rep.getId(), CrmScope.global(null)));
    }

    @Test
    @DisplayName("Phạm vi: rep chỉ mở account/deal của mình hoặc kho vùng; người ngoài nhận 404; hồ sơ chỉ liệt kê khách mình thấy")
    void scopeAppliesToAccountsAndDeals() {
        String tag = "ad" + uid();
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        territory(a, "VN", UserRole.SYSTEM_SALES, false);
        territory(b, "VN", UserRole.SYSTEM_SALES, false);

        String center = "TT scope " + uid();
        Integer ofA = contactService.create(new CreateContact("ad-" + uid() + "@example.com", center, "Của A", null, null, "VN", "test")).id();
        Integer ofB = contactService.create(new CreateContact("ad-" + uid() + "@example.com", center, "Của B", null, null, "VN", "test")).id();
        setOwner(ofA, a.getId());
        setOwner(ofB, b.getId());
        Integer abroad = newContact("TT xa " + uid(), "SG", "Tan");
        setOwner(abroad, null);

        Integer accountId = accountOf(ofA);
        assertEquals(accountId, accountOf(ofB));
        guard.requireAccount(accountId, a); // thấy nhờ khách của mình
        assertThrows(ResourceNotFoundException.class, () -> guard.requireAccount(accountOf(abroad), a), "kho nước khác");

        var detailForA = accountDetailService.detail(guard.requireAccount(accountId, a), guard.scopeOf(a));
        assertEquals(Set.of(ofA), detailForA.contacts().stream().map(c -> c.id()).collect(java.util.stream.Collectors.toSet()),
                "không lộ khách của đồng nghiệp");

        CrmAccount account = accountRepository.findById(accountId).orElseThrow();
        Integer dealOfB = dealService.create(account, new CreateDeal(ofB, b.getId(), new BigDecimal("100"), null, null), b.getId(), CrmScope.global(null)).deal().id();
        assertThrows(ResourceNotFoundException.class, () -> guard.requireDeal(dealOfB, a));
        guard.requireDeal(dealOfB, b);
        assertTrue(accountDetailService.detail(account, guard.scopeOf(a)).deals().stream().noneMatch(d -> d.id().equals(dealOfB)),
                "deal của người khác không lộ giá trị");
    }

    @Test
    @DisplayName("Vòng đời chỉ đi lên tự động, không đè DISQUALIFIED; đặt tay thì ghi thẳng")
    void lifecycleOnlyRisesAutomatically() {
        Integer id = newContact("TT life " + uid(), "VN", "Lan");
        assertEquals(CrmLifecycle.LEAD, contactRepository.findById(id).orElseThrow().getLifecycle());

        raise(id, CrmLifecycle.MQL, CrmLifecycle.below(CrmLifecycle.MQL));
        assertEquals(CrmLifecycle.MQL, contactRepository.findById(id).orElseThrow().getLifecycle());
        raise(id, CrmLifecycle.MQL, CrmLifecycle.below(CrmLifecycle.MQL));
        raise(id, CrmLifecycle.SQL, CrmLifecycle.below(CrmLifecycle.SQL));
        raise(id, CrmLifecycle.MQL, CrmLifecycle.below(CrmLifecycle.MQL));
        assertEquals(CrmLifecycle.SQL, contactRepository.findById(id).orElseThrow().getLifecycle(), "MQL không kéo SQL xuống");

        contactService.changeLifecycle(id, CrmLifecycle.DISQUALIFIED, null);
        raise(id, CrmLifecycle.SQL, CrmLifecycle.below(CrmLifecycle.SQL));
        assertEquals(CrmLifecycle.DISQUALIFIED, contactRepository.findById(id).orElseThrow().getLifecycle(), "tự động không đè DISQUALIFIED");

        contactService.changeLifecycle(id, CrmLifecycle.LEAD, null);
        assertEquals(CrmLifecycle.LEAD, contactRepository.findById(id).orElseThrow().getLifecycle());
    }

    @Test
    @DisplayName("Backfill: dry-run không ghi gì; chạy thật dựng account và deal đúng giai đoạn; chạy lại không tạo thêm")
    void backfillBuildsAccountsAndDealsOnce() {
        Integer id = newContact("TT backfill " + uid(), "VN", "Lan");
        // Giả lập khách tạo trước Phase B: chưa có account, đã ở PROPOSAL với giá trị dự kiến.
        jdbc.update("UPDATE crm_contacts SET account_id = NULL, stage = 'PROPOSAL', expected_value = 2500000 WHERE id = ?", id);

        var dry = backfill.run(true, null);
        assertTrue(dry.dryRun());
        assertTrue(dry.contactsWithoutAccount() >= 1);
        assertTrue(dry.dealsToCreate() >= 1);
        assertNull(accountOf(id), "dry-run không ghi");

        backfill.run(false, null);
        Integer accountId = accountOf(id);
        assertNotNull(accountId);
        var deals = dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
        assertEquals(1, deals.size());
        assertEquals(CrmStage.PROPOSAL, deals.get(0).getStage());
        assertEquals(0, new BigDecimal("2500000").compareTo(deals.get(0).getValue()));
        assertEquals(id, deals.get(0).getPrimaryContactId());

        backfill.run(false, null);
        assertEquals(accountId, accountOf(id));
        assertEquals(1, dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId).size(), "idempotent");
        assertEquals(0, backfill.run(true, null).contactsWithoutAccount() , "không còn khách thiếu account");
    }

    @Test
    @DisplayName("Hồ sơ 360°: trung tâm chưa nối MoovOS thì khối MoovOS trống")
    void accountWithoutPartnerHasNoMoovOsBlock() {
        Integer id = newContact("TT 360 " + uid(), "VN", "Lan");
        CrmAccount account = accountRepository.findById(accountOf(id)).orElseThrow();
        var detail = accountDetailService.detail(account, CrmScope.global(null));
        assertNull(detail.moovos());
        assertNull(detail.talent());
        assertEquals(1, detail.contacts().size());
    }

    @Test
    @DisplayName("Giao deal cho người khác: sales thường bị chặn, giám đốc nước thì được")
    void assigningDealToSomeoneElseNeedsManager() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        User other = user("Other", UserRole.SYSTEM_SALES);
        User director = user("GĐ", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        Integer c = newContact("TT giao " + uid(), "VN", "Lan");
        CrmAccount account = accountRepository.findById(accountOf(c)).orElseThrow();

        assertThrows(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class,
                () -> dealService.create(account, new CreateDeal(null, other.getId(), null, null, null), rep.getId(), guard.scopeOf(rep)));
        dealService.create(account, new CreateDeal(null, rep.getId(), null, null, null), rep.getId(), guard.scopeOf(rep)); // tự nhận thì được
        var given = dealService.create(account, new CreateDeal(null, other.getId(), null, null, null), director.getId(), guard.scopeOf(director));
        assertEquals(other.getId(), given.deal().ownerUserId());
    }

    @Test
    @DisplayName("Mở deal thứ hai (NEW) không kéo khách đang PROPOSAL về NEW; deal chính là deal ở giai đoạn xa nhất")
    void secondDealDoesNotRegressContact() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer id = newContact("TT hai deal " + uid(), "VN", "Lan");
        contactService.changeStage(id, new ChangeStage(CrmStage.PROPOSAL, null, null), null);
        CrmAccount account = accountRepository.findById(accountOf(id)).orElseThrow();

        dealService.create(account, new CreateDeal(id, rep.getId(), new BigDecimal("10"), null, null), rep.getId(), CrmScope.global(null));
        var contact = contactRepository.findById(id).orElseThrow();
        assertEquals(CrmStage.PROPOSAL, contact.getStage());
    }

    @Test
    @DisplayName("Mở lại khách WON/LOST về NEW bằng đường cũ rồi sửa deal đã đóng: khách không bị kéo ngược về WON")
    void reopenedContactIsNotRevertedByClosedDeal() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer id = newContact("TT mở lại " + uid(), "VN", "Lan");
        contactService.changeStage(id, new ChangeStage(CrmStage.WON, null, null), null);
        Integer dealId = dealRepository.findByAccountIdOrderByCreatedAtDesc(accountOf(id)).get(0).getId();

        contactService.changeStage(id, new ChangeStage(CrmStage.NEW, null, null), null);
        dealService.update(dealRepository.findById(dealId).orElseThrow(),
                new com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal(new BigDecimal("99"), null, false));
        assertEquals(CrmStage.NEW, contactRepository.findById(id).orElseThrow().getStage());
    }

    @Test
    @DisplayName("Đổi deal sang đúng giai đoạn đang ở (bấm đúp) không dời closed_at")
    void sameStageIsNoOp() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer c = newContact("TT đúp " + uid(), "VN", "Lan");
        CrmAccount account = accountRepository.findById(accountOf(c)).orElseThrow();
        Integer dealId = dealService.create(account, new CreateDeal(c, rep.getId(), null, null, null), rep.getId(), CrmScope.global(null)).deal().id();

        var first = dealService.changeStage(dealId, new ChangeDealStage(CrmStage.WON, null, null, null), rep.getId());
        var again = dealService.changeStage(dealId, new ChangeDealStage(CrmStage.WON, null, null, null), rep.getId());
        assertEquals(first.deal().closedAt(), again.deal().closedAt());
        assertEquals(first.history().size(), again.history().size());
    }

    @Test
    @DisplayName("Lần liên hệ đầu (NEW → CONTACTED) đi cùng deal: sửa deal sau đó không sao NEW ngược lại lên khách")
    void markContactedKeepsDealInSync() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer id = newContact("TT liên hệ " + uid(), "VN", "Lan");
        CrmAccount account = accountRepository.findById(accountOf(id)).orElseThrow();
        Integer dealId = dealService.create(account, new CreateDeal(id, rep.getId(), null, null, null), rep.getId(), CrmScope.global(null)).deal().id();

        new org.springframework.transaction.support.TransactionTemplate(txManager).executeWithoutResult(s ->
                contactService.markContactedIfNew(contactRepository.findById(id).orElseThrow(), rep.getId()));
        assertEquals(CrmStage.CONTACTED, dealRepository.findById(dealId).orElseThrow().getStage());

        dealService.update(dealRepository.findById(dealId).orElseThrow(),
                new com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.UpdateDeal(new BigDecimal("5"), null, false));
        assertEquals(CrmStage.CONTACTED, contactRepository.findById(id).orElseThrow().getStage());
    }

    @Test
    @DisplayName("GDPR: xoá khách ẩn danh account chỉ có khách đó, xoá lost_note, và deal của khách đã xoá không sửa được")
    void erasureCoversAccountAndDeal() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer id = newContact("TT xoá " + uid(), "VN", "Lan");
        contactService.changeStage(id, new ChangeStage(CrmStage.LOST, "Họ nói tên cá nhân", null), null);
        Integer accountId = accountOf(id);
        Integer dealId = dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId).get(0).getId();

        gdprService.erase(id, "Yêu cầu của chủ dữ liệu qua email", rep.getId());

        assertEquals("[đã xoá]", accountRepository.findById(accountId).orElseThrow().getName());
        assertNull(dealRepository.findById(dealId).orElseThrow().getLostNote());
        assertThrows(BusinessException.class, () -> dealService.changeStage(dealId,
                new ChangeDealStage(CrmStage.WON, null, null, null), rep.getId()));
        assertNull(contactRepository.findById(id).orElseThrow().getLostReason(), "không điền lại lý do mất vào dòng đã xoá");
    }

    @Test
    @DisplayName("Khách duy nhất của account đổi nước: account và deal đi theo; account nhiều người thì giữ nguyên")
    void accountFollowsSoleContactCountry() {
        Integer id = newContact("TT chuyển " + uid(), "VN", "Lan");
        contactService.changeStage(id, new ChangeStage(CrmStage.DEMO, null, null), null);
        Integer accountId = accountOf(id);

        contactService.patch(id, new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("country", "SG"));
        assertEquals("SG", accountRepository.findById(accountId).orElseThrow().getCountry());
        assertEquals("SG", dealRepository.findByAccountIdOrderByCreatedAtDesc(accountId).get(0).getCountry());

        String center = "TT chung " + uid();
        Integer a = newContact(center, "VN", "A");
        Integer b = newContact(center, "VN", "B");
        contactService.patch(a, new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("country", "SG"));
        assertEquals("VN", accountRepository.findById(accountOf(b)).orElseThrow().getCountry(), "tổ chức nhiều người giữ nguyên");
    }
}
