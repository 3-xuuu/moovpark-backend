package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.ChangeDealStage;
import com.moovpark.moovparkbackend.dto.request.CrmAccountRequests.CreateDeal;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Xuất CSV, nhật ký kiểm toán, bộ lọc chia sẻ và tín hiệu trên lịch sử giai đoạn deal (Phase 4). */
class CrmExportIT extends CrmScopeTestSupport {

    @Autowired CrmExportService exportService;
    @Autowired CrmSavedViewService viewService;
    @Autowired CrmDealService dealService;
    @Autowired CrmAccountRepository accountRepository;
    @Autowired CrmGdprService gdprService;

    private ContactFilter byTag(String tag) {
        return new ContactFilter(null, null, null, null, null, null, null, null, null, tag, null, null);
    }

    private Integer contactWith(String tag, String center, String email) {
        Integer id = contactService.create(new CreateContact(email, center, "Lan", "0912345678", "Hà Nội", "VN", "test")).id();
        contactService.setTags(id, java.util.Set.of(tag));
        return id;
    }

    @Test
    @DisplayName("CSV che email/SĐT, có BOM, chặn chèn công thức, bỏ khách đã xoá GDPR, ghi nhật ký che")
    void maskedExport() {
        String tag = "ex" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        contactWith(tag, "=HYPERLINK(\"http://x\")", "ex-" + uid() + "@example.com");
        Integer gone = contactWith(tag, "Đã xoá", "ex-" + uid() + "@example.com");
        gdprService.erase(gone, "Yêu cầu của chủ dữ liệu qua email", rep.getId());

        String csv = exportService.exportContacts(byTag(tag), false, null, rep, CrmScope.global(rep.getId()));

        assertTrue(csv.startsWith("﻿id,center,contact,email,phone"), "có BOM và dòng tiêu đề");
        assertTrue(csv.contains("\"'=HYPERLINK("), "ô bắt đầu bằng = được chèn dấu nháy");
        assertTrue(csv.contains("e***@example.com") || csv.contains("***@example.com"), "email che");
        assertFalse(csv.contains("0912345678"), "SĐT che");
        assertEquals(2, csv.split("\r\n").length, "tiêu đề + 1 khách (khách đã xoá không có)");
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_audit_events WHERE action = 'CONTACTS_EXPORT_MASKED' AND actor_user_id = ?",
                Integer.class, rep.getId()));
    }

    @Test
    @DisplayName("Bản đầy đủ: chỉ admin, cần lý do ≥10 ký tự, tối đa 3 lần/ngày, có email/SĐT thật và nhật ký kèm lý do")
    void fullExportRules() {
        String tag = "ex" + uid();
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        String email = "full-" + uid() + "@example.com";
        contactWith(tag, "TT đầy đủ", email);
        CrmScope scope = CrmScope.global(admin.getId());

        assertThrows(ForbiddenException.class, () -> exportService.exportContacts(byTag(tag), true, "Kiểm tra dữ liệu khách", rep, scope));
        assertThrows(BusinessException.class, () -> exportService.exportContacts(byTag(tag), true, "ngắn", admin, scope));

        String csv = exportService.exportContacts(byTag(tag), true, "Đối soát theo yêu cầu kế toán", admin, scope);
        assertTrue(csv.contains(email));
        assertTrue(csv.contains("0912345678"));
        exportService.exportContacts(byTag(tag), true, "Đối soát theo yêu cầu kế toán", admin, scope);
        exportService.exportContacts(byTag(tag), true, "Đối soát theo yêu cầu kế toán", admin, scope);
        BusinessException limit = assertThrows(BusinessException.class,
                () -> exportService.exportContacts(byTag(tag), true, "Đối soát theo yêu cầu kế toán", admin, scope));
        assertEquals("CRM_EXPORT_LIMIT", limit.getErrorCode());
        assertEquals(3, exportService.audit("CONTACTS_EXPORT", admin.getId(), null, null, null, 0, 50).total());
    }

    @Test
    @DisplayName("Nhật ký kiểm toán lọc theo thao tác và người làm, mới nhất trước")
    void auditFilters() {
        User admin = user("Admin", UserRole.SYSTEM_ADMIN);
        Integer id = contactWith("ex" + uid(), "TT audit", "ex-" + uid() + "@example.com");
        contactService.changeLifecycle(id, com.moovpark.moovparkbackend.models.enums.CrmLifecycle.MQL, admin.getId());
        contactService.changeLifecycle(id, com.moovpark.moovparkbackend.models.enums.CrmLifecycle.SQL, admin.getId());

        var page = exportService.audit("LIFECYCLE_CHANGE", admin.getId(), id, null, null, 0, 10);
        assertEquals(2, page.total());
        assertTrue(page.items().get(0).detail().contains("SQL"), "mới nhất trước");
    }

    @Test
    @DisplayName("Bộ lọc chia sẻ: đồng nghiệp thấy nhưng không sửa/xoá được; chủ sửa được tên, bộ lọc, chia sẻ")
    void sharedViews() {
        User a = user("A", UserRole.SYSTEM_SALES);
        User b = user("B", UserRole.SYSTEM_SALES);
        SavedFilter filter = new SavedFilter(null, CrmStage.DEMO, null, null, null, null, null, null);
        var shared = viewService.create(a.getId(), "Đội " + uid(), filter, true);
        var privateView = viewService.create(a.getId(), "Riêng " + uid(), filter, false);

        var forB = viewService.list(b.getId());
        assertTrue(forB.stream().anyMatch(v -> v.id().equals(shared.id()) && !v.owned() && v.shared()));
        assertFalse(forB.stream().anyMatch(v -> v.id().equals(privateView.id())), "bộ lọc riêng không lộ");

        assertThrows(ResourceNotFoundException.class, () -> viewService.update(b.getId(), shared.id(), "Đổi", filter, false));
        assertThrows(ResourceNotFoundException.class, () -> viewService.delete(b.getId(), shared.id()));

        var updated = viewService.update(a.getId(), shared.id(), "Tên mới", filter, false);
        assertEquals("Tên mới", updated.name());
        assertFalse(updated.shared());
        assertTrue(viewService.list(b.getId()).stream().noneMatch(v -> v.id().equals(shared.id())), "gỡ chia sẻ thì đồng nghiệp hết thấy");
        assertThrows(BusinessException.class, () -> viewService.update(a.getId(), shared.id(), "  ", filter, false));

        // Vắng `shared` (client cũ) = giữ nguyên, không gỡ chia sẻ của cả đội.
        var reshared = viewService.update(a.getId(), shared.id(), "Tên mới", filter, true);
        assertTrue(viewService.update(a.getId(), shared.id(), "Đổi tên", filter, null).shared());
        assertTrue(reshared.shared());
        assertTrue(viewService.list(b.getId()).stream().anyMatch(v -> v.id().equals(shared.id())));
    }

    @Test
    @DisplayName("Lịch sử giai đoạn deal ghi mã lý do, giá trị lúc đó và đường đổi (DEAL / CONTACT)")
    void dealStageEventsCarrySignals() {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer contactId = contactWith("ex" + uid(), "TT sự kiện " + uid(), "ex-" + uid() + "@example.com");
        var account = accountRepository.findById(contactRepository.findById(contactId).orElseThrow().getAccountId()).orElseThrow();
        Integer dealId = dealService.create(account, new CreateDeal(contactId, rep.getId(), new BigDecimal("500"), null, null), rep.getId(), CrmScope.global(null)).deal().id();
        dealService.changeStage(dealId, new ChangeDealStage(CrmStage.LOST, "PRICE", "đắt", null), rep.getId());

        var rows = jdbc.queryForList("SELECT to_stage, reason_code, value, via FROM crm_deal_stage_events WHERE deal_id = ? ORDER BY id", dealId);
        assertEquals("NEW", rows.get(0).get("to_stage"));
        assertEquals("DEAL", rows.get(0).get("via"));
        assertEquals("LOST", rows.get(1).get("to_stage"));
        assertEquals("PRICE", rows.get(1).get("reason_code"));
        assertEquals(0, new BigDecimal("500").compareTo((BigDecimal) rows.get(1).get("value")));

        // Đường cũ của khách: via = CONTACT.
        Integer other = contactWith("ex" + uid(), "TT cũ " + uid(), "ex-" + uid() + "@example.com");
        contactService.changeStage(other, new com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage(CrmStage.DEMO, null, null), rep.getId());
        Integer acc = contactRepository.findById(other).orElseThrow().getAccountId();
        assertEquals("CONTACT", jdbc.queryForObject("SELECT e.via FROM crm_deal_stage_events e JOIN crm_deals d ON d.id = e.deal_id WHERE d.account_id = ?",
                String.class, acc));
    }
}
