package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Phạm vi dữ liệu CRM theo vùng (Phase A). Mọi khách tạo ở đây có tag riêng nên danh sách so sánh không lẫn dữ liệu của
 * test khác.
 */
class CrmScopeIT extends CrmScopeTestSupport {

    @Autowired CrmCampaignService campaignService;
    @Autowired CrmTemplateService templateService;
    @Autowired com.moovpark.moovparkbackend.repositories.CrmAccountRepository accountRepository;
    @Autowired CrmDealService dealService;

    @Test
    @DisplayName("Sales A mở khách của sales B → 404 (cùng thông báo như khách không tồn tại); thấy khách của mình và kho vùng")
    void repCannotOpenAnotherRepsContact() {
        String tag = "sc" + uid();
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        territory(a, "VN", UserRole.SYSTEM_SALES, false);
        territory(b, "VN", UserRole.SYSTEM_SALES, false);
        Integer ofB = contact(tag, "VN", "Hà Nội", b.getId());
        Integer ofA = contact(tag, "VN", "Hà Nội", a.getId());
        Integer pool = contact(tag, "VN", "Hà Nội", null);
        Integer abroad = contact(tag, "SG", null, null);

        assertThrows(ResourceNotFoundException.class, () -> guard.requireVisible(ofB, a));
        assertThrows(ResourceNotFoundException.class, () -> guard.requireContact(ofB, a));
        assertThrows(ResourceNotFoundException.class, () -> guard.requireVisible(abroad, a), "kho nước khác không thấy");
        guard.requireVisible(ofA, a);
        guard.requireVisible(pool, a);

        assertEquals(Set.of(ofA, pool), visibleIds(a, tag));
        assertEquals(Set.of(ofB, pool), visibleIds(b, tag));
    }

    @Test
    @DisplayName("Đã có quy tắc tỉnh thì kho chưa gán chỉ hiện cho người khớp quy tắc")
    void unassignedPoolFollowsRulesOnceTheyExist() {
        String tag = "sc" + uid();
        User danang = user("Đà Nẵng", UserRole.SYSTEM_SALES);
        User hue = user("Huế", UserRole.SYSTEM_SALES);
        territory(danang, "VN", UserRole.SYSTEM_SALES, false);
        territory(hue, "VN", UserRole.SYSTEM_SALES, false);
        rule("VN", "DA-NANG", danang);
        rule("VN", "HUE", hue);
        Integer inDanang = contact(tag, "VN", "Đà Nẵng", null);
        Integer inHue = contact(tag, "VN", "Thừa Thiên Huế", null);

        assertEquals(Set.of(inDanang), visibleIds(danang, tag));
        assertEquals(Set.of(inHue), visibleIds(hue, tag));
    }

    @Test
    @DisplayName("UAT 10.2.1: Sales không có vùng thấy khách của mình + kho lead chưa gán")
    void repWithoutTerritorySeesOwnAndUnassignedPool() {
        String tag = "sc" + uid();
        User lone = user("Lone", UserRole.SYSTEM_SALES);
        Integer own = contact(tag, "VN", "Hà Nội", lone.getId());
        Integer pool = contact(tag, "VN", "Hà Nội", null);

        assertEquals(Set.of(own, pool), visibleIds(lone, tag));
    }

    @Test
    @DisplayName("Giám đốc VN thấy khách VN (cả đã gán lẫn chưa), không thấy SG; admin thấy hết")
    void directorSeesOwnCountryOnly() {
        String tag = "sc" + uid();
        User director = user("GĐ VN", UserRole.SYSTEM_SALES);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        Integer vnOwned = contact(tag, "VN", "Hà Nội", rep.getId());
        Integer vnPool = contact(tag, "VN", "Hà Nội", null);
        Integer sg = contact(tag, "SG", null, null);

        assertEquals(CrmScope.Level.COUNTRIES, guard.scopeOf(director).level());
        assertTrue(guard.scopeOf(director).manager());
        assertEquals(Set.of(vnOwned, vnPool), visibleIds(director, tag));
        assertEquals(Set.of(vnOwned, vnPool, sg), visibleIds(admin, tag));
        assertThrows(ResourceNotFoundException.class, () -> guard.requireVisible(sg, director));
    }

    @Test
    @DisplayName("Marketing không gắn nước thấy toàn cầu; marketing gắn SG chỉ thấy SG")
    void marketingScopeDependsOnTerritory() {
        String tag = "sc" + uid();
        User hq = user("MKT HQ", UserRole.SYSTEM_MARKETING);
        User sgOnly = user("MKT SG", UserRole.SYSTEM_MARKETING);
        territory(sgOnly, "SG", UserRole.SYSTEM_MARKETING, false);
        Integer vn = contact(tag, "VN", "Hà Nội", null);
        Integer sg = contact(tag, "SG", null, null);

        assertTrue(guard.scopeOf(hq).isGlobal());
        assertEquals(Set.of(vn, sg), visibleIds(hq, tag));
        assertEquals(Set.of(sg), visibleIds(sgOnly, tag));
    }

    @Test
    @DisplayName("Danh sách, số đếm theo bộ lọc và preview chiến dịch cho cùng một tập khách")
    void listCountAndCampaignPreviewAgree() {
        String tag = "sc" + uid();
        User mkt = user("MKT SG", UserRole.SYSTEM_MARKETING);
        territory(mkt, "SG", UserRole.SYSTEM_MARKETING, false);
        contact(tag, "VN", "Hà Nội", null);
        contact(tag, "SG", null, null);
        contact(tag, "SG", null, null);
        Integer templateId = templateService.create(new SaveTemplate("Sc " + uid(), CrmTemplateKind.CAMPAIGN, "Tiêu đề", "Xin chào"), 1).id();
        var scope = guard.scopeOf(mkt);

        int listed = visibleIds(mkt, tag).size();
        long counted = contactRepository.count(CrmContactSpecs.fromFilter(tagFilter(tag), mkt.getId(), scope));
        var preview = campaignService.preview(new PreviewCampaign(templateId,
                new CampaignFilter(null, null, null, null, null, tag, null)), mkt.getId(), scope);

        assertEquals(2, listed);
        assertEquals(listed, counted);
        assertEquals(listed, preview.matching());
    }

    @Test
    @DisplayName("Bulk: có một id ngoài phạm vi thì cả lô bị từ chối")
    void bulkRejectsWholeBatchWhenAnyIdIsOutOfScope() {
        String tag = "sc" + uid();
        User a = user("A", UserRole.SYSTEM_SALES);
        territory(a, "VN", UserRole.SYSTEM_SALES, false);
        Integer mine = contact(tag, "VN", "Hà Nội", a.getId());
        Integer abroad = contact(tag, "SG", null, null);

        guard.requireAllVisible(Set.of(mine), a);
        assertThrows(ResourceNotFoundException.class, () -> guard.requireAllVisible(Set.of(mine, abroad), a));
    }

    @Test
    @DisplayName("Sales chỉ nhận khách chưa gán cho chính mình; không giành khách người khác, không gán hộ người khác")
    void repCanOnlyTakeUnassignedForSelf() {
        String tag = "sc" + uid();
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        territory(a, "VN", UserRole.SYSTEM_SALES, false);
        territory(b, "VN", UserRole.SYSTEM_SALES, false);
        Integer pool = contact(tag, "VN", "Hà Nội", null);
        Integer ofB = contact(tag, "VN", "Hà Nội", b.getId());
        var scopeA = guard.scopeOf(a);

        assertThrows(ForbiddenException.class, () -> contactService.assignOwner(pool, new AssignOwner(b.getId(), null, null), a, scopeA),
                "không gán hộ người khác");
        assertThrows(ForbiddenException.class, () -> contactService.assignOwner(ofB, new AssignOwner(a.getId(), null, null), a, scopeA),
                "không giành khách người khác");

        var taken = contactService.assignOwner(pool, new AssignOwner(a.getId(), null, true), a, scopeA);
        assertEquals(a.getId(), taken.ownerUserId());
        assertTrue(contactRepository.findById(pool).orElseThrow().getOwnerAssignedAt() != null, "ghi lúc gán để tính hạn nhận lead");
    }

    @Test
    @DisplayName("Giám đốc nước giao khách cho sales có vùng ở nước đó; người không có vùng bị từ chối")
    void directorAssignsOnlyToSalesWithTerritoryInThatCountry() {
        String tag = "sc" + uid();
        User director = user("GĐ", UserRole.SYSTEM_SALES);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        User inVn = user("Có vùng", UserRole.SYSTEM_SALES);
        territory(inVn, "VN", UserRole.SYSTEM_SALES, false);
        User elsewhere = user("Vùng SG", UserRole.SYSTEM_SALES);
        territory(elsewhere, "SG", UserRole.SYSTEM_SALES, false);
        Integer pool = contact(tag, "VN", "Hà Nội", null);
        var scope = guard.scopeOf(director);

        var ok = contactService.assignOwner(pool, new AssignOwner(inVn.getId(), null, null), director, scope);
        assertEquals(inVn.getId(), ok.ownerUserId());
        var ex = assertThrows(BusinessException.class,
                () -> contactService.assignOwner(pool, new AssignOwner(elsewhere.getId(), null, null), director, scope));
        assertEquals("CRM_OWNER_OUT_OF_TERRITORY", ex.getErrorCode());
    }

    @Autowired CrmTerritoryRuleService ruleService;

    @Test
    @DisplayName("Giám đốc VN kiêm marketing có vùng SG: thấy khách SG nhưng KHÔNG quản được SG (manager tính theo từng nước)")
    void managerStatusIsPerCountry() {
        User u = user("Vừa GĐ vừa MKT", UserRole.SYSTEM_SALES, UserRole.SYSTEM_MARKETING);
        territory(u, "VN", UserRole.SYSTEM_SALES, true);
        territory(u, "SG", UserRole.SYSTEM_MARKETING, false);
        var scope = guard.scopeOf(u);

        assertTrue(scope.seesCountry("SG"));
        assertTrue(scope.canReassignIn("VN"));
        assertTrue(!scope.canReassignIn("SG"), "chỉ thấy SG, không phải giám đốc SG");
        assertThrows(ForbiddenException.class, () -> ruleService.add(u, scope, "SG", null, null, u.getId()));
    }

    @Test
    @DisplayName("Quy tắc vùng: sales thường bị từ chối, giám đốc chỉ sửa nước mình, admin sửa mọi nước")
    void territoryRulesAreRestrictedToManagers() {
        User director = user("GĐ VN", UserRole.SYSTEM_SALES);
        territory(director, "VN", UserRole.SYSTEM_SALES, true);
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        User sgRep = user("Rep SG", UserRole.SYSTEM_SALES);
        territory(sgRep, "SG", UserRole.SYSTEM_SALES, false);
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);

        assertThrows(ForbiddenException.class, () -> ruleService.add(rep, guard.scopeOf(rep), "VN", "DA-NANG", null, rep.getId()));
        var created = ruleService.add(director, guard.scopeOf(director), "VN", "DA-NANG", null, rep.getId());
        ruleRepository.findById(created.id()).ifPresent(r -> { /* dọn bằng AfterEach của nền */ });
        createdRuleIdsToClean.add(created.id());
        assertThrows(ForbiddenException.class, () -> ruleService.add(director, guard.scopeOf(director), "SG", null, null, sgRep.getId()),
                "giám đốc VN không sửa quy tắc SG");
        var sg = ruleService.add(admin, guard.scopeOf(admin), "SG", null, null, sgRep.getId());
        createdRuleIdsToClean.add(sg.id());
        var noTerritory = assertThrows(BusinessException.class,
                () -> ruleService.add(admin, guard.scopeOf(admin), "VN", "HUE", null, user("Không vùng", UserRole.SYSTEM_SALES).getId()));
        assertEquals("CRM_RULE_USER_NO_TERRITORY", noTerritory.getErrorCode());
    }

    @Test
    @DisplayName("Giám đốc thấy account và deal của nước mình theo luật nước (không cần là chủ khách nào); giám đốc nước khác thì 404")
    void directorSeesAccountsAndDealsByCountry() {
        User vn = user("GĐ VN", UserRole.SYSTEM_SALES);
        User sg = user("GĐ SG", UserRole.SYSTEM_SALES);
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(vn, "VN", UserRole.SYSTEM_SALES, true);
        territory(sg, "SG", UserRole.SYSTEM_SALES, true);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        Integer contactId = contact("sc" + uid(), "VN", "Hà Nội", rep.getId());
        Integer accountId = contactRepository.findById(contactId).orElseThrow().getAccountId();
        var account = accountRepository.findById(accountId).orElseThrow();
        Integer dealId = dealService.create(account, new com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal(
                contactId, rep.getId(), null, null, null), rep.getId(), CrmScope.global(null)).deal().id();

        guard.requireAccount(accountId, vn);
        guard.requireDeal(dealId, vn);
        assertThrows(ResourceNotFoundException.class, () -> guard.requireAccount(accountId, sg));
        assertThrows(ResourceNotFoundException.class, () -> guard.requireDeal(dealId, sg));
    }
}
