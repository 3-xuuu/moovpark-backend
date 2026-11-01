package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmBulkRequests.BulkAction;
import com.moovpark.moovparkbackend.dto.request.CrmBulkRequests.BulkOp;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.BulkResult;
import com.moovpark.moovparkbackend.dto.response.CrmBulkResponses.Skipped;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Thao tác hàng loạt (Phase 4): đích theo id hoặc theo bộ lọc + số đã thấy, quyền, bỏ qua từng khách kèm lý do. */
class CrmBulkIT extends CrmScopeTestSupport {

    @Autowired CrmBulkService bulkService;

    private BulkAction ids(BulkOp op, List<Integer> ids, Set<String> tags) {
        return new BulkAction(op, ids, null, null, null, null, null, tags);
    }

    private ContactFilter byTag(String tag) {
        return new ContactFilter(null, null, null, null, null, null, null, null, null, tag, null, null);
    }

    @Test
    @DisplayName("Thêm tag theo id: khách ngoài phạm vi và khách đã xoá GDPR bị bỏ qua (NOT_FOUND), còn lại được áp")
    void tagsSkipOutOfScopeAndErased() {
        String tag = "bk" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer mine = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer pool = contact(tag, "VN", "Hà Nội", null);
        Integer abroad = contact(tag, "SG", null, null);
        Integer erased = contact(tag, "VN", "Hà Nội", rep.getId());
        jdbc.update("UPDATE crm_contacts SET erased_at = now() WHERE id = ?", erased);

        BulkResult r = bulkService.run(ids(BulkOp.ADD_TAGS, List.of(mine, pool, abroad, erased), Set.of("moi-" + tag)), rep, guard.scopeOf(rep));

        assertEquals(4, r.requested());
        assertEquals(2, r.updated());
        assertEquals(Set.of(abroad, erased), r.skipped().stream().map(Skipped::id).collect(java.util.stream.Collectors.toSet()));
        assertTrue(r.skipped().stream().allMatch(s -> s.reason().equals("NOT_FOUND")));
        assertTrue(contactService.detail(mine).tags().contains("moi-" + tag));
        assertTrue(!contactService.detail(abroad).tags().contains("moi-" + tag));
    }

    @Test
    @DisplayName("Marketing chỉ được thêm/gỡ tag; gán phụ trách hay đổi giai đoạn bị chặn")
    void marketingOnlyTags() {
        String tag = "bk" + uid();
        User mkt = user("MKT", UserRole.SYSTEM_MARKETING);
        Integer id = contact(tag, "VN", "Hà Nội", null);

        assertThrows(ForbiddenException.class, () -> bulkService.run(
                new BulkAction(BulkOp.ASSIGN_OWNER, List.of(id), null, null, mkt.getId(), null, null, null), mkt, CrmScope.global(mkt.getId())));
        assertThrows(ForbiddenException.class, () -> bulkService.run(
                new BulkAction(BulkOp.CHANGE_STAGE, List.of(id), null, null, null, CrmStage.CONTACTED, null, null), mkt, CrmScope.global(mkt.getId())));
        assertEquals(1, bulkService.run(ids(BulkOp.ADD_TAGS, List.of(id), Set.of("x-" + tag)), mkt, CrmScope.global(mkt.getId())).updated());
    }

    @Test
    @DisplayName("Đích theo bộ lọc cần đúng số đã thấy: lệch thì CRM_BULK_STALE và không đổi gì; đúng thì áp cho cả nhóm")
    void filterTargetNeedsMatchingCount() {
        String tag = "bk" + uid();
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        List<Integer> all = List.of(contact(tag, "VN", "Hà Nội", null), contact(tag, "VN", "Hà Nội", null), contact(tag, "VN", "Hà Nội", null));
        CrmScope scope = guard.scopeOf(admin);

        ConflictException stale = assertThrows(ConflictException.class, () -> bulkService.run(
                new BulkAction(BulkOp.ADD_TAGS, null, byTag(tag), 2, null, null, null, Set.of("z-" + tag)), admin, scope));
        assertEquals("CRM_BULK_STALE", stale.getErrorCode());
        assertTrue(contactService.detail(all.get(0)).tags().stream().noneMatch(t -> t.startsWith("z-")));

        BulkResult r = bulkService.run(new BulkAction(BulkOp.ADD_TAGS, null, byTag(tag), 3, null, null, null, Set.of("z-" + tag)), admin, scope);
        assertEquals(3, r.updated());
        assertTrue(contactService.detail(all.get(2)).tags().contains("z-" + tag));
    }

    @Test
    @DisplayName("Danh sách id có phần tử trống và expectedCount âm là lỗi 400, không phải 500")
    void nullIdsAndNegativeCount() {
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        CrmScope scope = guard.scopeOf(admin);
        assertThrows(BusinessException.class, () -> bulkService.run(ids(BulkOp.ADD_TAGS, java.util.Arrays.asList(1, null), Set.of("a")), admin, scope));
        assertThrows(BusinessException.class, () -> bulkService.run(
                new BulkAction(BulkOp.ADD_TAGS, null, byTag("x"), -1, null, null, null, Set.of("a")), admin, scope));
    }

    @Test
    @DisplayName("Đích phải có đúng một trong hai: id hoặc bộ lọc (kèm số đã thấy)")
    void targetValidation() {
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        CrmScope scope = guard.scopeOf(admin);
        assertThrows(BusinessException.class, () -> bulkService.run(ids(BulkOp.ADD_TAGS, List.of(), Set.of("a")), admin, scope));
        assertThrows(BusinessException.class, () -> bulkService.run(
                new BulkAction(BulkOp.ADD_TAGS, List.of(1), byTag("x"), 1, null, null, null, Set.of("a")), admin, scope));
        assertThrows(BusinessException.class, () -> bulkService.run(
                new BulkAction(BulkOp.ADD_TAGS, null, byTag("x"), null, null, null, null, Set.of("a")), admin, scope));
    }

    @Test
    @DisplayName("Đổi giai đoạn: sang LOST thiếu lý do thì từng khách vào skipped với mã lý do; có lý do thì đổi và deal đi theo")
    void changeStagePerContactWithReasons() {
        String tag = "bk" + uid();
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        Integer a = contact(tag, "VN", "Hà Nội", null);
        Integer b = contact(tag, "VN", "Hà Nội", null);
        CrmScope scope = guard.scopeOf(admin);

        BulkResult noReason = bulkService.run(new BulkAction(BulkOp.CHANGE_STAGE, List.of(a, b), null, null, null, CrmStage.LOST, null, null), admin, scope);
        assertEquals(0, noReason.updated());
        assertTrue(noReason.skipped().stream().allMatch(s -> s.reason().equals("CRM_LOST_REASON_REQUIRED")));

        BulkResult ok = bulkService.run(new BulkAction(BulkOp.CHANGE_STAGE, List.of(a, b), null, null, null, CrmStage.CONTACTED, null, null), admin, scope);
        assertEquals(2, ok.updated());
        assertEquals(CrmStage.CONTACTED, contactService.detail(a).stage());
        Integer accountId = contactRepository.findById(a).orElseThrow().getAccountId();
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_deals WHERE account_id = ? AND stage = 'CONTACTED'", Integer.class, accountId));
    }

    @Test
    @DisplayName("Gán phụ trách: sales thường không giao cho người khác (FORBIDDEN, vào skipped) nhưng nhận khách chưa gán về mình được")
    void assignOwnerRespectsScopeRules() {
        String tag = "bk" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        User other = user("Other", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        territory(other, "VN", UserRole.SYSTEM_SALES, false);
        Integer pool = contact(tag, "VN", "Hà Nội", null);
        CrmScope scope = guard.scopeOf(rep);

        BulkResult toOther = bulkService.run(new BulkAction(BulkOp.ASSIGN_OWNER, List.of(pool), null, null, other.getId(), null, null, null), rep, scope);
        assertEquals(0, toOther.updated());
        assertEquals("FORBIDDEN", toOther.skipped().get(0).reason());

        BulkResult toSelf = bulkService.run(new BulkAction(BulkOp.ASSIGN_OWNER, List.of(pool), null, null, rep.getId(), null, null, null), rep, scope);
        assertEquals(1, toSelf.updated());
        assertEquals(rep.getId(), contactService.detail(pool).ownerUserId());
    }
}
