package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Hồ sơ khách Phase 3: timeline theo con trỏ, Focus, chiến dịch đã nhận, gợi ý tag, chi tiết mở rộng, mức sử dụng MoovOS. */
class CrmProfileIT extends CrmScopeTestSupport {

    @Autowired CrmActivityService activityService;
    @Autowired CrmProfileService profileService;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmAccountUsageService usageService;
    @Autowired PartnerRepository partnerRepository;
    @Autowired CrmAccountDetailService accountDetailService;
    @Autowired com.moovpark.moovparkbackend.repositories.CrmAccountRepository accountRepository;
    @Autowired CrmAccountService accountService;

    private Integer newContact() {
        return contact("pf" + uid(), "VN", "Hà Nội", null);
    }

    @Test
    @DisplayName("Timeline con trỏ: đi hết lịch sử không lặp, không sót, kể cả các dòng trùng giờ; mỗi dòng có id loại:id")
    void cursorWalksWholeHistoryWithoutDuplicatesOrGaps() {
        Integer id = newContact();
        LocalDateTime t = LocalDateTime.now().minusHours(5).withNano(0);
        for (int i = 0; i < 4; i++) { // hai cặp ghi chú trùng giờ để thử ranh giới
            activityService.addNote(id, new AddNote(CrmNoteType.NOTE, "n" + i, t.minusMinutes(i / 2), null), 1);
        }
        activityService.createTask(id, new CreateTask("Gọi lại", t.plusHours(1), null), 1);
        contactService.changeStage(id, new ChangeStage(CrmStage.CONTACTED, null, null), 1);

        List<String> all = new ArrayList<>();
        String cursor = null;
        int guard = 0;
        do {
            var slice = activityService.timelineBefore(id, cursor, 2, null);
            slice.items().forEach(i -> all.add(i.id()));
            cursor = slice.nextBefore();
            assertTrue(++guard < 20, "con trỏ phải kết thúc");
        } while (cursor != null);

        assertEquals(new HashSet<>(all).size(), all.size(), "không dòng nào lặp");
        var paged = activityService.timeline(id, 0, 100);
        assertEquals(paged.items().size(), all.size(), "cùng số dòng với timeline trang");
        assertTrue(all.stream().allMatch(s -> s.matches("[A-Z]+:\\d+")));
    }

    @Test
    @DisplayName("Timeline con trỏ: 30 ghi chú CÙNG một giờ (nhập hàng loạt) vẫn đi hết không lặp không sót, theo id số giảm")
    void cursorHandlesManyRowsWithTheSameTimestamp() {
        Integer id = newContact();
        LocalDateTime same = LocalDateTime.now().minusDays(1).withNano(0);
        for (int i = 0; i < 30; i++) {
            activityService.addNote(id, new AddNote(CrmNoteType.NOTE, "bulk " + i, same, null), 1);
        }
        List<String> all = new ArrayList<>();
        String cursor = null;
        int guard = 0;
        do {
            var slice = activityService.timelineBefore(id, cursor, 7, Set.of("NOTE"));
            slice.items().forEach(i -> all.add(i.id()));
            cursor = slice.nextBefore();
            assertTrue(++guard < 20);
        } while (cursor != null);

        assertEquals(30, all.size());
        assertEquals(30, new HashSet<>(all).size(), "không lặp");
        List<Long> numbers = all.stream().map(s -> Long.parseLong(s.substring(s.indexOf(':') + 1))).toList();
        assertEquals(numbers.stream().sorted(java.util.Comparator.reverseOrder()).toList(), numbers, "id số giảm dần, không theo chuỗi");
        assertThrows(BusinessException.class, () -> activityService.timelineBefore(id, "2026-01-01T00:00|note:abc", 5, null));
        assertThrows(BusinessException.class, () -> activityService.timelineBefore(id, "2026-01-01T00:00|NOTE:x", 5, null));
    }

    @Test
    @DisplayName("Thư chiến dịch gửi sau không làm mất 'khách chờ trả lời'; thư trả lời đang xếp hàng thì tính là đã trả lời")
    void campaignBlastIsNotAReply() {
        Integer id = newContact();
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED)
                .fromAddress("khach@example.com").subject("Hỏi giá").sentAt(LocalDateTime.now().minusHours(2)).build());
        Integer templateId = templateService.create(new SaveTemplate("T " + uid(), CrmTemplateKind.CAMPAIGN, "Tiêu đề", "Xin chào"), 1).id();
        CrmCampaign camp = campaignRepository.save(CrmCampaign.builder().name("Bản tin " + uid()).templateId(templateId).filters("{}")
                .status(CrmCampaignStatus.DONE).createdByUserId(1).queuedAt(LocalDateTime.now()).build());
        messageRepository.save(CrmMessage.builder().contactId(id).campaignId(camp.getId()).direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.SENT).fromAddress("news@moovpark.com").subject("Bản tin").sentAt(LocalDateTime.now()).build());
        assertNotNull(profileService.focus(id).awaitingReply(), "bản tin không trả lời câu hỏi của khách");

        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.OUT).status(CrmMessageStatus.QUEUED)
                .fromAddress("sales@moovpark.com").subject("Re: Hỏi giá").build());
        assertNull(profileService.focus(id).awaitingReply(), "thư trả lời đang xếp hàng đã tính");
    }

    @Test
    @DisplayName("Timeline con trỏ: lọc theo loại, con trỏ hỏng báo lỗi, trường cấu trúc của giai đoạn và cuộc gọi")
    void cursorFilterCursorValidationAndStructuredFields() {
        Integer id = newContact();
        activityService.addNote(id, new AddNote(CrmNoteType.CALL, "Gọi khách", null, null, "ANSWERED", 120, null), 1);
        contactService.changeStage(id, new ChangeStage(CrmStage.CONTACTED, null, null), 1);

        var notes = activityService.timelineBefore(id, null, 10, Set.of("NOTE")).items();
        assertTrue(notes.stream().allMatch(i -> i.kind().equals("NOTE")));
        TimelineItem call = notes.get(0);
        assertEquals("ANSWERED", call.outcome());
        assertEquals(120, call.durationSeconds());
        assertFalse(call.isSystem());

        TimelineItem stage = activityService.timelineBefore(id, null, 10, Set.of("STAGE")).items().get(0);
        assertEquals("NEW", stage.stageFrom());
        assertEquals("CONTACTED", stage.stageTo());
        assertEquals("NEW → CONTACTED", stage.title(), "giữ title cho web cũ");

        assertThrows(BusinessException.class, () -> activityService.timelineBefore(id, "hỏng", 10, null));
        assertThrows(BusinessException.class, () -> activityService.timelineBefore(id, "không-phải-giờ|NOTE:1", 10, null));
    }

    @Test
    @DisplayName("Focus: lead chờ nhận ưu tiên hơn, rồi khách chờ trả lời, rồi hẹn quá hạn; trả lời xong thì hết chờ")
    void focusSuggestionPriority() {
        Integer id = newContact();
        assertEquals("NONE", profileService.focus(id).suggestion());

        jdbc.update("UPDATE crm_contacts SET next_follow_up_at = now() - interval '1 hour' WHERE id = ?", id);
        assertEquals("FOLLOW_UP_OVERDUE", profileService.focus(id).suggestion());

        LocalDateTime received = LocalDateTime.now().minusMinutes(30);
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED)
                .fromAddress("khach@example.com").subject("Hỏi giá").textBody("Cho em xin báo giá").sentAt(received).build());
        var focus = profileService.focus(id);
        assertEquals("REPLY", focus.suggestion());
        assertNotNull(focus.awaitingReply());
        assertEquals("Hỏi giá", focus.awaitingReply().subject());

        jdbc.update("UPDATE crm_contacts SET assignment_status = 'PENDING', accept_expires_at = now() + interval '1 hour' WHERE id = ?", id);
        assertEquals("ACCEPT_LEAD", profileService.focus(id).suggestion());

        jdbc.update("UPDATE crm_contacts SET assignment_status = 'ACCEPTED' WHERE id = ?", id);
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.OUT).status(CrmMessageStatus.SENT)
                .fromAddress("sales@moovpark.com").subject("Re: Hỏi giá").sentAt(LocalDateTime.now()).build());
        assertNull(profileService.focus(id).awaitingReply(), "đã trả lời thì hết chờ");
        assertEquals("FOLLOW_UP_OVERDUE", profileService.focus(id).suggestion());
    }

    @Test
    @DisplayName("Thư tự động (vắng mặt) không tính là khách đang chờ trả lời")
    void autoRepliesDoNotAwaitAnswer() {
        Integer id = newContact();
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED)
                .fromAddress("inbound-auto").subject("Vắng mặt").sentAt(LocalDateTime.now()).build());
        assertNull(profileService.focus(id).awaitingReply());
    }

    @Test
    @DisplayName("Chiến dịch đã nhận: tên chiến dịch, cờ mở/bấm/bounce/huỷ; thư 1-1 không lẫn vào")
    void campaignsReceived() {
        Integer id = newContact();
        Integer templateId = templateService.create(new SaveTemplate("T " + uid(), CrmTemplateKind.CAMPAIGN, "Tiêu đề", "Xin chào"), 1).id();
        CrmCampaign camp = campaignRepository.save(CrmCampaign.builder().name("Đợt thu " + uid()).templateId(templateId).filters("{}")
                .status(CrmCampaignStatus.DONE).createdByUserId(1).queuedAt(LocalDateTime.now()).build());
        messageRepository.save(CrmMessage.builder().contactId(id).campaignId(camp.getId()).direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.DELIVERED).fromAddress("news@moovpark.com").subject("Bản tin").sentAt(LocalDateTime.now())
                .openedAt(LocalDateTime.now()).clickedAt(LocalDateTime.now()).build());
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.OUT).status(CrmMessageStatus.SENT)
                .fromAddress("sales@moovpark.com").subject("Thư tay").sentAt(LocalDateTime.now()).build());

        var list = profileService.campaigns(id);
        assertEquals(1, list.size());
        assertEquals(camp.getName(), list.get(0).campaignName());
        assertTrue(list.get(0).opened());
        assertTrue(list.get(0).clicked());
        assertFalse(list.get(0).bounced());
    }

    @Test
    @DisplayName("Gợi ý tag theo tiền tố, không phân biệt hoa thường, ký tự % không khớp mọi tag")
    void tagSuggestions() {
        String p = "zq" + uid().substring(0, 4);
        Integer id = newContact();
        contactService.setTags(id, Set.of(p + "-vip", p + "-moi", "khac-" + uid()));

        assertEquals(List.of(p + "-moi", p + "-vip"), profileService.tags(p.toUpperCase()));
        assertTrue(profileService.tags("%").size() <= 20);
        assertFalse(profileService.tags("%").contains("zzzz-không-có"));
        assertTrue(profileService.tags(null).size() <= 20);
    }

    @Test
    @DisplayName("Chi tiết khách: tên người phụ trách, điểm tách theo nguồn (chỉ ở GET), cờ chưa xác minh")
    void detailExtras() {
        User rep = user("Chị Lan Sales", UserRole.SYSTEM_SALES);
        Integer id = contact("pf" + uid(), "VN", "Hà Nội", rep.getId());

        var detail = contactService.detail(id);
        assertEquals("Chị Lan Sales", detail.ownerName());
        assertNotNull(detail.scoreBreakdown());
        assertEquals(0, detail.scoreBreakdown().total());
        assertFalse(detail.unverified());

        var afterWrite = contactService.changeStage(id, new ChangeStage(CrmStage.CONTACTED, null, null), 1);
        assertNull(afterWrite.scoreBreakdown(), "lệnh ghi không tốn 3 câu đếm điểm");
        assertEquals("Chị Lan Sales", afterWrite.ownerName());

        jdbc.update("UPDATE crm_contacts SET source = 'INBOUND' WHERE id = ?", id);
        assertTrue(contactService.detail(id).unverified());
    }

    @Test
    @DisplayName("Mức sử dụng MoovOS: tính sẵn cho account đã nối tenant, account chưa nối thì không có dòng")
    void accountUsageComputedForLinkedAccountsOnly() {
        User owner = user("owner", UserRole.COMPLEX);
        Partner tenant = partnerRepository.save(Partner.builder().name("TT-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").country("VN").build());
        Integer withPartner = contactService.create(new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact(
                "pf-" + uid() + "@example.com", "TT usage " + uid(), "Lan", null, null, "VN", "test")).id();
        Integer without = newContact();
        Integer accountA = contactRepository.findById(withPartner).orElseThrow().getAccountId();
        Integer accountB = contactRepository.findById(without).orElseThrow().getAccountId();
        jdbc.update("UPDATE crm_accounts SET partner_id = ? WHERE id = ?", tenant.getId(), accountA);
        jdbc.update("INSERT INTO students (full_name, root_tenant_id, status, created_at, updated_at) VALUES ('HS A', ?, 'ACTIVE', now(), now())", tenant.getId());
        jdbc.update("INSERT INTO students (full_name, root_tenant_id, status, created_at, updated_at) VALUES ('HS B', ?, 'INACTIVE', now(), now())", tenant.getId());

        assertTrue(usageService.recomputeAll() >= 1);

        assertEquals(1, jdbc.queryForObject("SELECT active_students FROM crm_account_usage WHERE account_id = ?", Integer.class, accountA));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_account_usage WHERE account_id = ?", Integer.class, accountB));
        usageService.recomputeAll(); // idempotent: chạy lại không lỗi, không nhân đôi
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_account_usage WHERE account_id = ?", Integer.class, accountA));

        // Hồ sơ hiện số liệu của đúng tenant; nối account sang tenant khác thì số cũ bị ẩn (chờ lần tính đêm sau).
        var account = accountRepository.findById(accountA).orElseThrow();
        assertNotNull(accountDetailService.detail(account, CrmScope.global(null)).moovos().usage());
        Partner other = partnerRepository.save(Partner.builder().name("TT-" + uid()).type(PartnerType.COMPLEX).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").country("VN").build());
        jdbc.update("UPDATE crm_accounts SET partner_id = ? WHERE id = ?", other.getId(), accountA);
        assertNull(accountDetailService.detail(accountRepository.findById(accountA).orElseThrow(), CrmScope.global(null)).moovos().usage());
        // Gỡ liên kết: dòng cũ bị xoá ở lần tính kế tiếp.
        jdbc.update("UPDATE crm_accounts SET partner_id = NULL WHERE id = ?", accountA);
        usageService.recomputeAll();
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_account_usage WHERE account_id = ?", Integer.class, accountA));
    }
}
