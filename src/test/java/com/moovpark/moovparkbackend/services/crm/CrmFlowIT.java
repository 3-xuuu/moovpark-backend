package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.EmployerInquiry;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.EmployerInquiryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Luồng CRM email trên Postgres thật: khử trùng khách, giai đoạn bán, hàng đợi gửi (thử lại / bỏ cuộc),
 * webhook Resend, đồng bộ từ trung tâm có sẵn.
 *
 * <p>Thay {@link MailGateway} bằng mock để điều khiển Resend "thành công / lỗi tạm / lỗi vĩnh viễn" mà không gọi mạng.
 * Job outbox định kỳ tắt trong profile test ({@code app.crm.mail.outbox-enabled=false}); test tự gọi
 * {@code processOutbox()}. Không {@code @Transactional} cả class vì service tự mở transaction riêng và cần commit thật.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmFlowIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmActivityService activityService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmContactSyncService syncService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmEventRepository eventRepository;
    @Autowired PartnerRepository partnerRepository;
    @Autowired EmployerInquiryRepository employerInquiryRepository;
    @Autowired UserRepository userRepository;

    @MockBean MailGateway mailGateway;

    // ───────────────────────── fixtures ─────────────────────────

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    @Autowired com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    /** Cùng thứ tự tham số với bộ lọc đời cũ của danh sách (giai đoạn, nguồn, phụ trách, chưa gán, tỉnh, điểm, im lặng, tag, q). */
    private static ContactFilter filter(CrmStage stage, com.moovpark.moovparkbackend.models.enums.CrmSource source,
                                        Integer ownerId, boolean unassigned, String province, Integer minScore,
                                        Integer silentDays, String tag, String q) {
        return new ContactFilter(q, stage, source, ownerId, null, unassigned, province, minScore, silentDays, tag);
    }

    private void patch(CrmContact c, String json) {
        try {
            contactService.patch(c.getId(), objectMapper.readTree(json));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private User salesUser() {
        return userRepository.save(User.builder()
                .username("crm-sales-" + uid() + "@test.local").email("crm-sales-" + uid() + "@test.local")
                .password("{noop}x").fullName("sales").isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build());
    }

    private CrmContact newContact(String email) {
        var detail = contactService.create(new CreateContact(email, "Sao Mai " + uid(), "Lan", "0901234567",
                "Hà Nội", "VN", "Khách tự để lại thông tin"));
        return contactRepository.findById(detail.id()).orElseThrow();
    }

    private String freshEmail() {
        return "khach-" + uid() + "@example.com";
    }

    private static String webhook(String type, String emailId, String extraData) {
        return "{\"type\":\"" + type + "\",\"created_at\":\"2026-10-28T05:00:00.000Z\",\"data\":{\"email_id\":\""
                + emailId + "\"" + extraData + "}}";
    }

    /** Tạo khách, xếp hàng một thư và gửi thành công; trả về thư với providerId đã có. */
    private CrmMessage sentMessage(CrmContact contact, String providerId) {
        when(mailGateway.send(any())).thenReturn(new MailGateway.SendResult(providerId));
        var queued = messageService.queueOneToOne(contact.getId(), new SendMessage(null, "Chào", "Nội dung"), 1);
        outboxService.processOutbox();
        return messageRepository.findById(queued.messageId()).orElseThrow();
    }

    // ───────────────────────── khách ─────────────────────────

    @Test
    @DisplayName("Email trùng (khác hoa/thường, có khoảng trắng) không tạo khách thứ hai; đồng bộ chỉ điền chỗ trống")
    void upsertDeduplicatesByEmail() {
        String email = freshEmail();
        var first = contactService.upsert(new CrmContactService.UpsertCommand(email, null, "Lan", null, null, null,
                CrmSource.IMPORT, null, null, "file"));
        var second = contactService.upsert(new CrmContactService.UpsertCommand("  " + email.toUpperCase() + " ",
                "Trung tâm Sao Mai", "Mai", "0909", "Huế", "VN", CrmSource.PARTNER, 7, null, "sync"));

        assertTrue(first.created());
        assertFalse(second.created());
        assertEquals(first.contact().getId(), second.contact().getId());
        CrmContact c = contactRepository.findById(first.contact().getId()).orElseThrow();
        assertEquals("Lan", c.getContactName(), "tên nhân viên đã có không bị ghi đè");
        assertEquals("Trung tâm Sao Mai", c.getCenterName(), "chỗ trống được điền");
        assertEquals(CrmSource.IMPORT, c.getSource(), "nguồn ban đầu giữ nguyên");
    }

    @Test
    @DisplayName("Tạo thủ công trùng email trả lỗi nghiệp vụ; email sai định dạng bị từ chối")
    void createRejectsDuplicateAndInvalidEmail() {
        String email = freshEmail();
        newContact(email);

        assertThrows(BusinessException.class, () -> newContact(email));
        assertThrows(BusinessException.class, () -> newContact("khong-phai-email"));
    }

    @Test
    @DisplayName("Chuyển LOST bắt buộc lý do; mở lại xoá lý do; mọi lần đổi đều có dòng lịch sử")
    void stageChangeRules() {
        CrmContact c = newContact(freshEmail());
        User sales = salesUser();

        assertThrows(BusinessException.class,
                () -> contactService.changeStage(c.getId(), new ChangeStage(CrmStage.LOST, "  "), sales.getId()));

        var lost = contactService.changeStage(c.getId(), new ChangeStage(CrmStage.LOST, "Chọn đối thủ"), sales.getId());
        assertEquals(CrmStage.LOST, lost.stage());
        assertEquals("Chọn đối thủ", lost.lostReason());

        var reopened = contactService.changeStage(c.getId(), new ChangeStage(CrmStage.CONTACTED, null), sales.getId());
        assertNull(reopened.lostReason());

        long stageRows = activityService.timeline(c.getId(), 0, 100).items().stream().filter(t -> t.kind().equals("STAGE")).count();
        assertEquals(2, stageRows);
    }

    @Test
    @DisplayName("Ghi chú cuộc gọi đẩy NEW→CONTACTED, ghi chú thường thì không; ghi bù không kéo mốc hoạt động lùi")
    void notesAndFirstContact() {
        CrmContact c = newContact(freshEmail());
        User sales = salesUser();

        activityService.addNote(c.getId(), new AddNote(CrmNoteType.NOTE, "khách quen sếp", null, null), sales.getId());
        assertEquals(CrmStage.NEW, contactRepository.findById(c.getId()).orElseThrow().getStage());

        activityService.addNote(c.getId(), new AddNote(CrmNoteType.CALL, "gọi hỏi giá", null,
                LocalDateTime.now().plusDays(2)), sales.getId());
        CrmContact afterCall = contactRepository.findById(c.getId()).orElseThrow();
        assertEquals(CrmStage.CONTACTED, afterCall.getStage());
        assertNotNull(afterCall.getNextFollowUpAt());

        LocalDateTime lastBefore = afterCall.getLastActivityAt();
        activityService.addNote(c.getId(), new AddNote(CrmNoteType.ZALO, "nhắn bù hôm qua", LocalDateTime.now().minusDays(1), null),
                sales.getId());
        assertEquals(lastBefore, contactRepository.findById(c.getId()).orElseThrow().getLastActivityAt());

        assertThrows(BusinessException.class, () -> activityService.addNote(c.getId(),
                new AddNote(CrmNoteType.CALL, "tương lai", LocalDateTime.now().plusDays(1), null), sales.getId()));
    }

    // ───────────────────────── hàng đợi gửi ─────────────────────────

    @Test
    @DisplayName("Xếp hàng rồi gửi: thư QUEUED→SENT có providerId, khách NEW→CONTACTED; gửi lần 2 không gửi lại")
    void queueThenSend() {
        CrmContact c = newContact(freshEmail());

        CrmMessage m = sentMessage(c, "re_abc_" + uid());

        assertEquals(CrmMessageStatus.SENT, m.getStatus());
        assertNotNull(m.getProviderId());
        assertNotNull(m.getSentAt());
        assertEquals(CrmStage.CONTACTED, contactRepository.findById(c.getId()).orElseThrow().getStage());
        assertEquals(0, outboxService.processOutbox(), "không còn thư đến hạn");
    }

    @Test
    @DisplayName("Lỗi tạm: thư vẫn QUEUED, hẹn giờ thử lại; hết hạn hẹn thì gửi được")
    void retryableFailureThenSuccess() {
        CrmContact c = newContact(freshEmail());
        when(mailGateway.send(any()))
                .thenThrow(new MailGatewayException("Resend HTTP 503", true))
                .thenReturn(new MailGateway.SendResult("re_ok_" + uid()));
        var queued = messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chào", "Nội dung"), 1);

        assertEquals(0, outboxService.processOutbox());
        CrmMessage afterFail = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.QUEUED, afterFail.getStatus());
        assertTrue(afterFail.getNextAttemptAt().isAfter(LocalDateTime.now()), "chưa tới giờ thử lại");
        assertEquals(0, outboxService.processOutbox(), "chưa tới hạn thì không gửi");

        afterFail.setNextAttemptAt(LocalDateTime.now().minusSeconds(1));
        messageRepository.save(afterFail);
        assertEquals(1, outboxService.processOutbox());
        assertEquals(CrmMessageStatus.SENT, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Lỗi vĩnh viễn: thư FAILED ngay, không thử lại")
    void permanentFailureIsFinal() {
        CrmContact c = newContact(freshEmail());
        when(mailGateway.send(any())).thenThrow(new MailGatewayException("Resend HTTP 422", false));
        var queued = messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chào", "Nội dung"), 1);

        outboxService.processOutbox();

        CrmMessage m = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.FAILED, m.getStatus());
        assertNull(m.getNextAttemptAt());
        assertEquals("Resend HTTP 422", m.getLastError());
    }

    @Test
    @DisplayName("Soạn thiếu nội dung và template không tồn tại đều bị từ chối")
    void composeValidation() {
        CrmContact c = newContact(freshEmail());

        assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chỉ tiêu đề", " "), 1));
        assertThrows(RuntimeException.class,
                () -> messageService.queueOneToOne(c.getId(), new SendMessage(999_999, null, null), 1));
    }

    // ───────────────────────── webhook ─────────────────────────

    @Test
    @DisplayName("Webhook đã gửi → delivered → opened → clicked cập nhật thư; gửi lặp cùng svix-id bị bỏ qua")
    void webhookUpdatesMessageAndDeduplicates() {
        CrmContact c = newContact(freshEmail());
        String providerId = "re_wh_" + uid();
        CrmMessage m = sentMessage(c, providerId);
        String svix = "msg_" + uid();

        assertEquals(CrmWebhookService.Outcome.APPLIED, webhookService.handle(svix, webhook("email.delivered", providerId, "")));
        assertEquals(CrmWebhookService.Outcome.DUPLICATE, webhookService.handle(svix, webhook("email.delivered", providerId, "")));
        webhookService.handle("msg_" + uid(), webhook("email.opened", providerId, ""));
        webhookService.handle("msg_" + uid(), webhook("email.clicked", providerId, ""));

        CrmMessage after = messageRepository.findById(m.getId()).orElseThrow();
        assertEquals(CrmMessageStatus.DELIVERED, after.getStatus());
        assertNotNull(after.getOpenedAt());
        assertNotNull(after.getClickedAt());
        assertTrue(eventRepository.existsBySvixId(svix));
    }

    @Test
    @DisplayName("Sự kiện của thư không thuộc CRM (mã đăng nhập Talent...) bị bỏ qua và không lưu")
    void webhookIgnoresForeignMail() {
        String svix = "msg_" + uid();

        assertEquals(CrmWebhookService.Outcome.IGNORED,
                webhookService.handle(svix, webhook("email.delivered", "re_not_ours_" + uid(), "")));
        assertFalse(eventRepository.existsBySvixId(svix));
    }

    @Test
    @DisplayName("Bounce vĩnh viễn chặn khách (không gửi 1-1 nữa); bounce tạm thì không; delivered đến muộn không ghi đè")
    void bounceBlocksContactOnlyWhenPermanent() {
        CrmContact transientC = newContact(freshEmail());
        String transientId = "re_t_" + uid();
        sentMessage(transientC, transientId);
        webhookService.handle("msg_" + uid(), webhook("email.bounced", transientId,
                ",\"bounce\":{\"type\":\"Transient\",\"subType\":\"MailboxFull\",\"message\":\"full\"}"));
        assertNull(contactRepository.findById(transientC.getId()).orElseThrow().getBouncedAt());

        CrmContact hardC = newContact(freshEmail());
        String hardId = "re_h_" + uid();
        CrmMessage hardMsg = sentMessage(hardC, hardId);
        webhookService.handle("msg_" + uid(), webhook("email.bounced", hardId,
                ",\"bounce\":{\"type\":\"Permanent\",\"subType\":\"General\",\"message\":\"no such user\"}"));
        webhookService.handle("msg_" + uid(), webhook("email.delivered", hardId, ""));

        assertEquals(CrmMessageStatus.BOUNCED, messageRepository.findById(hardMsg.getId()).orElseThrow().getStatus(),
                "delivered đến muộn không đưa thư bounce về trạng thái tốt");
        assertNotNull(contactRepository.findById(hardC.getId()).orElseThrow().getBouncedAt());
        assertFalse(contactRepository.findById(hardC.getId()).orElseThrow().canReceiveCampaign());
        assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(hardC.getId(), new SendMessage(null, "Lại", "Gửi"), 1));
    }

    @Test
    @DisplayName("Khiếu nại spam đánh dấu khách complained")
    void complaintMarksContact() {
        CrmContact c = newContact(freshEmail());
        String providerId = "re_c_" + uid();
        sentMessage(c, providerId);

        webhookService.handle("msg_" + uid(), webhook("email.complained", providerId, ""));

        assertNotNull(contactRepository.findById(c.getId()).orElseThrow().getComplainedAt());
    }

    @Test
    @DisplayName("Body webhook không phải JSON bị từ chối")
    void webhookRejectsGarbage() {
        assertThrows(BusinessException.class, () -> webhookService.handle("msg_" + uid(), "đây không phải json"));
    }

    // ───────────────────────── đồng bộ ─────────────────────────

    @Test
    @DisplayName("Đồng bộ kéo trung tâm và đăng ký tuyển dụng vào CRM; chạy lại không tạo trùng")
    void syncIsIdempotent() {
        String centerEmail = freshEmail();
        String inquiryEmail = freshEmail();
        User owner = userRepository.save(User.builder()
                .username("crm-owner-" + uid() + "@test.local").email("crm-owner-" + uid() + "@test.local")
                .password("{noop}x").fullName("owner").isActive(true).roles(Set.of(UserRole.CENTER)).build());
        Partner center = partnerRepository.save(Partner.builder()
                .name("Trung tâm CRM " + uid()).type(PartnerType.CENTER).userId(owner.getId())
                .status(PartnerStatus.ACTIVATE).planName("PRO").email(centerEmail).province("Đà Nẵng").build());
        employerInquiryRepository.save(EmployerInquiry.builder()
                .name("Chị Hoa").email(inquiryEmail).centerName("Trung tâm Talent " + uid()).phone("0911222333").build());

        syncService.syncAll();

        CrmContact fromPartner = contactRepository.findByEmail(centerEmail).orElseThrow();
        assertEquals(CrmSource.PARTNER, fromPartner.getSource());
        assertEquals(center.getId(), fromPartner.getPartnerId());
        assertEquals("Đà Nẵng", fromPartner.getProvince());
        assertEquals(CrmSource.EMPLOYER_INQUIRY, contactRepository.findByEmail(inquiryEmail).orElseThrow().getSource());

        var second = syncService.syncAll();
        assertEquals(0, second.created(), "chạy lại không tạo thêm khách nào");
    }

    @Test
    @DisplayName("Tìm theo email chính xác ra đúng khách; danh sách chỉ trả email đã che")
    void searchByEmailAndMasking() {
        String email = freshEmail();
        CrmContact c = newContact(email);

        var page = contactService.search(filter(null, null, null, false, null, null, null, null, email), null, 0, 25);

        assertEquals(1, page.total());
        assertEquals(c.getId(), page.items().get(0).id());
        assertFalse(page.items().get(0).emailMasked().contains(email));
        assertTrue(page.items().get(0).emailMasked().startsWith(email.substring(0, 1) + "***@"));
    }

    @Test
    @DisplayName("Dòng thời gian gộp thư, ghi chú, đổi giai đoạn theo thứ tự mới nhất trước")
    void timelineMergesSources() {
        CrmContact c = newContact(freshEmail());
        sentMessage(c, "re_tl_" + uid());
        activityService.addNote(c.getId(), new AddNote(CrmNoteType.NOTE, "ghi chú", null, null), 1);

        var kinds = activityService.timeline(c.getId(), 0, 100).items().stream().map(TimelineItem::kind).toList();

        assertTrue(kinds.containsAll(java.util.List.of("MESSAGE_OUT", "NOTE", "STAGE")), kinds.toString());
        var times = activityService.timeline(c.getId(), 0, 100).items().stream().map(TimelineItem::at).toList();
        assertEquals(times.stream().sorted(java.util.Comparator.reverseOrder()).toList(), times);
    }

    @Test
    @DisplayName("Dòng thời gian phân trang: các trang nối lại đúng bản đầy đủ, không lặp, không mất, kể cả dòng cùng giờ")
    void timelinePagesJoinIntoFullTimeline() {
        CrmContact c = newContact(freshEmail());
        User sales = salesUser();
        sentMessage(c, "re_page_" + uid());
        LocalDateTime tie = LocalDateTime.now().minusHours(1);
        // Hai ghi chú cùng giờ: thứ tự giữa chúng phải giống nhau ở mọi lần gọi.
        activityService.addNote(c.getId(), new AddNote(CrmNoteType.NOTE, "ghi chú A", tie, null), sales.getId());
        activityService.addNote(c.getId(), new AddNote(CrmNoteType.NOTE, "ghi chú B", tie, null), sales.getId());
        activityService.addNote(c.getId(), new AddNote(CrmNoteType.NOTE, "ghi chú C", tie.minusMinutes(5), null), sales.getId());
        for (int i = 1; i <= 2; i++) {
            activityService.createTask(c.getId(), new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask(
                    "Việc " + i, LocalDateTime.now().plusDays(i), sales.getId()), 1);
        }

        var full = activityService.timeline(c.getId(), 0, 100);
        java.util.List<TimelineItem> joined = new java.util.ArrayList<>();
        for (int page = 0; page * 2 < full.total(); page++) {
            var part = activityService.timeline(c.getId(), page, 2);
            assertTrue(part.items().size() <= 2, "mỗi trang tối đa 2 dòng");
            assertEquals(full.total(), part.total());
            joined.addAll(part.items());
        }

        assertEquals(full.items().size(), full.total());
        assertEquals(full.items(), joined);
        assertTrue(activityService.timeline(c.getId(), 50, 2).items().isEmpty(), "trang quá cuối trả rỗng, không lỗi");
    }

    @Test
    @DisplayName("Lọc danh sách: từng điều kiện và tổ hợp ra đúng khách; % và _ trong ô tìm kiếm là ký tự thường")
    void searchFilters() {
        String province = "P" + uid();
        String tag = "t" + uid();
        User sales = salesUser();

        CrmContact a = newContact(freshEmail());
        patch(a, "{\"centerName\":\"Alpha " + uid() + "\",\"contactName\":\"Lan\",\"province\":\"" + province + "\",\"country\":\"VN\"}");
        contactService.setTags(a.getId(), Set.of(tag.toUpperCase()));
        contactService.assignOwner(a.getId(), new AssignOwner(sales.getId()));
        contactService.changeStage(a.getId(), new ChangeStage(CrmStage.DEMO, null), sales.getId());
        CrmContact stored = contactRepository.findById(a.getId()).orElseThrow();
        stored.setScore(50);
        contactRepository.save(stored);

        CrmContact b = newContact(freshEmail());
        patch(b, "{\"centerName\":\"Beta " + uid() + "\",\"contactName\":\"Mai\",\"province\":\"" + province + "\",\"country\":\"VN\"}");

        CrmContact c = newContact(freshEmail());
        patch(c, "{\"centerName\":\"Gamma100%_" + uid() + "\",\"contactName\":\"Hoa\",\"province\":\"" + province + "\",\"country\":\"VN\"}");

        java.util.function.Function<ContactFilter, Set<Integer>> ids = f ->
                contactService.search(f, null, 0, 100).items().stream()
                        .map(com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary::id)
                        .collect(java.util.stream.Collectors.toSet());

        assertEquals(Set.of(a.getId(), b.getId(), c.getId()),
                ids.apply(filter(null, null, null, false, province, null, null, null, null)));
        assertEquals(Set.of(a.getId(), b.getId(), c.getId()),
                ids.apply(filter(null, null, null, false, province.toLowerCase(), null, null, null, null)),
                "tỉnh khớp không phân biệt hoa thường");
        assertEquals(Set.of(a.getId(), b.getId(), c.getId()),
                ids.apply(filter(null, null, null, false, "  " + province.substring(2) + " ", null, null, null, null)),
                "tỉnh khớp một phần, bỏ khoảng trắng hai đầu");
        assertEquals(Set.of(a.getId()),
                ids.apply(filter(null, null, null, false, province, null, null, tag, null)),
                "tag được chuẩn hoá chữ thường ở cả lúc lưu lẫn lúc lọc");
        assertEquals(Set.of(b.getId(), c.getId()),
                ids.apply(filter(null, null, null, true, province, null, null, null, null)));
        assertEquals(Set.of(a.getId()),
                ids.apply(filter(null, null, sales.getId(), false, province, null, null, null, null)));
        assertEquals(Set.of(a.getId()),
                ids.apply(filter(CrmStage.DEMO, null, null, false, province, null, null, null, null)));
        assertEquals(Set.of(a.getId()),
                ids.apply(filter(null, null, null, false, province, 40, null, null, null)));
        assertEquals(Set.of(a.getId(), b.getId(), c.getId()),
                ids.apply(filter(null, null, null, false, province, null, 0, null, null)),
                "im lặng từ 0 ngày: mọi khách tạo trước bây giờ");
        assertEquals(Set.of(),
                ids.apply(filter(null, null, null, false, province, null, 1, null, null)),
                "khách vừa tạo chưa im lặng quá 1 ngày");
        assertEquals(Set.of(b.getId()),
                ids.apply(filter(null, null, null, false, province, null, null, null, "bEtA")));
        assertEquals(Set.of(c.getId()),
                ids.apply(filter(null, null, null, false, province, null, null, null, "100%_")),
                "% và _ khớp đúng ký tự, không phải ký tự đại diện");
        assertEquals(Set.of(c.getId()),
                ids.apply(filter(null, null, null, false, province, null, null, null, "%")));
        assertEquals(100, contactService.search(
                filter(null, null, null, false, null, null, null, null, null), null, 0, 1000).size(),
                "kích thước trang bị chặn ở 100");
    }

    /** Khách mang một tag riêng của test, để mỗi test chỉ thấy khách do chính nó tạo. */
    private CrmContact taggedContact(String tag, String centerName, String province, int score) {
        CrmContact c = newContact(freshEmail());
        contactService.setTags(c.getId(), Set.of(tag));
        CrmContact stored = contactRepository.findById(c.getId()).orElseThrow();
        stored.setCenterName(centerName);
        stored.setProvince(province);
        stored.setScore(score);
        return contactRepository.save(stored);
    }

    @Test
    @DisplayName("Sắp xếp danh sách: cột cho phép, tăng/giảm, không phân biệt hoa thường, giá trị trống luôn cuối, các trang nối lại không lặp không mất")
    void searchSortsOnAllowedColumns() {
        String tag = "s" + uid();
        User sales = salesUser();
        CrmContact x = taggedContact(tag, "bravo " + uid(), "Bravo", 10);
        CrmContact y = taggedContact(tag, "Alpha " + uid(), "alpha", 30);
        CrmContact z = taggedContact(tag, "Charlie " + uid(), null, 0);
        activityService.addNote(x.getId(), new AddNote(CrmNoteType.CALL, "đã gọi", null, null), sales.getId());

        var byTag = filter(null, null, null, false, null, null, null, tag, null);
        java.util.function.BiFunction<CrmContactService.ContactSort, org.springframework.data.domain.Sort.Direction,
                java.util.List<Integer>> order = (sort, dir) -> contactService.search(byTag, null, 0, 100, sort, dir).items().stream()
                .map(com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary::id).toList();
        var asc = org.springframework.data.domain.Sort.Direction.ASC;
        var desc = org.springframework.data.domain.Sort.Direction.DESC;

        assertEquals(java.util.List.of(y.getId(), x.getId(), z.getId()), order.apply(CrmContactService.ContactSort.CENTER, asc),
                "tên trung tâm sắp không phân biệt hoa thường");
        assertEquals(java.util.List.of(z.getId(), x.getId(), y.getId()), order.apply(CrmContactService.ContactSort.CENTER, desc));
        assertEquals(java.util.List.of(y.getId(), x.getId(), z.getId()), order.apply(CrmContactService.ContactSort.PROVINCE, asc));
        assertEquals(java.util.List.of(x.getId(), y.getId(), z.getId()), order.apply(CrmContactService.ContactSort.PROVINCE, desc),
                "tỉnh trống xuống cuối cả khi sắp giảm dần");
        assertEquals(java.util.List.of(y.getId(), x.getId(), z.getId()), order.apply(CrmContactService.ContactSort.SCORE, desc));
        assertEquals(java.util.List.of(z.getId(), x.getId(), y.getId()), order.apply(CrmContactService.ContactSort.SCORE, asc));
        assertEquals(java.util.List.of(x.getId(), y.getId(), z.getId()), order.apply(CrmContactService.ContactSort.LAST_ACTIVITY, desc),
                "khách chưa từng liên hệ ở cuối, hai khách trống giữ thứ tự id");
        assertEquals(java.util.List.of(x.getId(), y.getId(), z.getId()), order.apply(CrmContactService.ContactSort.LAST_ACTIVITY, asc));

        java.util.List<Integer> joined = new java.util.ArrayList<>();
        for (int page = 0; page < 3; page++) {
            joined.addAll(contactService.search(byTag, null, page, 1, CrmContactService.ContactSort.LAST_ACTIVITY, desc).items().stream()
                    .map(com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary::id).toList());
        }
        assertEquals(order.apply(CrmContactService.ContactSort.LAST_ACTIVITY, desc), joined,
                "các trang cỡ 1 nối lại đúng bản đầy đủ kể cả khi nhiều khách cùng giá trị");
    }

    @Test
    @DisplayName("Tag hàng loạt: chỉ đổi khách đã chọn, thêm và gỡ chuẩn hoá chữ thường, gỡ thắng khi trùng, id lạ bị bỏ qua, không có tag thì lỗi")
    void bulkTagsChangeOnlySelectedContacts() {
        CrmContact a = newContact(freshEmail());
        CrmContact b = newContact(freshEmail());
        CrmContact untouched = newContact(freshEmail());
        contactService.setTags(a.getId(), Set.of("cu", "giu"));
        contactService.setTags(untouched.getId(), Set.of("cu"));

        int updated = contactService.bulkTags(java.util.List.of(a.getId(), b.getId(), -1),
                Set.of("  Khach Moi ", "xung dot"), Set.of("CU", "xung dot"));

        assertEquals(2, updated, "id không tồn tại bị bỏ qua");
        assertEquals(Set.of("giu", "khach moi"), contactService.detail(a.getId()).tags());
        assertEquals(Set.of("khach moi"), contactService.detail(b.getId()).tags());
        assertEquals(Set.of("cu"), contactService.detail(untouched.getId()).tags(), "khách không chọn không đổi");

        BusinessException none = assertThrows(BusinessException.class,
                () -> contactService.bulkTags(java.util.List.of(a.getId()), Set.of(" "), null));
        assertEquals("CRM_TAGS_REQUIRED", none.getErrorCode());
    }

    @Test
    @DisplayName("Cần theo dõi: chỉ khách của tôi, đã tới hạn, chưa chốt/mất; liên hệ xong thì hẹn quá hạn tự xoá, hẹn tương lai giữ")
    void followUpQueue() {
        User sales = salesUser();
        User other = salesUser();
        CrmContact due = newContact(freshEmail());
        CrmContact future = newContact(freshEmail());
        CrmContact won = newContact(freshEmail());
        CrmContact notMine = newContact(freshEmail());
        for (CrmContact c : new CrmContact[]{due, future, won}) contactService.assignOwner(c.getId(), new AssignOwner(sales.getId()));
        contactService.assignOwner(notMine.getId(), new AssignOwner(other.getId()));
        due = setFollowUp(due, LocalDateTime.now().minusDays(2));
        future = setFollowUp(future, LocalDateTime.now().plusDays(2));
        won = setFollowUp(won, LocalDateTime.now().minusDays(1));
        notMine = setFollowUp(notMine, LocalDateTime.now().minusDays(1));
        contactService.changeStage(won.getId(), new ChangeStage(CrmStage.WON, null), sales.getId());

        Set<Integer> mine = contactService.followUps(sales.getId(), 0, 100).items().stream()
                .map(com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary::id)
                .collect(java.util.stream.Collectors.toSet());

        assertEquals(Set.of(due.getId()), mine);

        activityService.addNote(due.getId(), new AddNote(CrmNoteType.CALL, "đã gọi", null, null), sales.getId());
        assertNull(contactRepository.findById(due.getId()).orElseThrow().getNextFollowUpAt(), "hẹn quá hạn được xoá sau khi liên hệ");
        activityService.addNote(future.getId(), new AddNote(CrmNoteType.CALL, "gọi sớm", null, null), sales.getId());
        assertNotNull(contactRepository.findById(future.getId()).orElseThrow().getNextFollowUpAt(), "hẹn tương lai giữ nguyên");
        assertTrue(contactService.followUps(sales.getId(), 0, 100).items().isEmpty());
    }

    @Test
    @DisplayName("Cần theo dõi: phân trang ổn định khi nhiều khách có cùng giờ hẹn và trả tổng từ máy chủ")
    void followUpPaginationIsStable() {
        User sales = salesUser();
        LocalDateTime dueAt = LocalDateTime.now().minusHours(1);
        CrmContact first = newContact(freshEmail());
        CrmContact second = newContact(freshEmail());
        CrmContact third = newContact(freshEmail());
        for (CrmContact contact : new CrmContact[]{first, second, third}) {
            contactService.assignOwner(contact.getId(), new AssignOwner(sales.getId()));
            setFollowUp(contact, dueAt);
        }

        var firstPage = contactService.followUps(sales.getId(), 0, 2);
        var secondPage = contactService.followUps(sales.getId(), 1, 2);

        assertEquals(3, firstPage.total());
        assertEquals(3, secondPage.total());
        assertEquals(java.util.List.of(first.getId(), second.getId()),
                firstPage.items().stream().map(item -> item.id()).toList());
        assertEquals(java.util.List.of(third.getId()),
                secondPage.items().stream().map(item -> item.id()).toList());
    }

    @Test
    @DisplayName("Việc của tôi phân trang: chỉ việc chưa xong của đúng người, hạn gần nhất trước, kèm tổng server")
    void openTasksArePagedAndOrdered() {
        User sales = salesUser();
        User other = salesUser();
        CrmContact c = newContact(freshEmail());
        var soon = activityService.createTask(c.getId(),
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask("Gọi lại", LocalDateTime.now().plusHours(1), sales.getId()), 1);
        var later = activityService.createTask(c.getId(),
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask("Gửi báo giá", LocalDateTime.now().plusDays(1), sales.getId()), 1);
        activityService.createTask(c.getId(),
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask("Việc người khác", LocalDateTime.now().plusHours(2), other.getId()), 1);
        var done = activityService.createTask(c.getId(),
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask("Đã xong", LocalDateTime.now().plusHours(3), sales.getId()), 1);
        activityService.completeTask(done.id());

        var firstPage = activityService.openTasks(sales.getId(), 0, 1);
        var secondPage = activityService.openTasks(sales.getId(), 1, 1);

        assertEquals(2, firstPage.total());
        assertEquals(2, secondPage.total());
        assertEquals(java.util.List.of(soon.id()), firstPage.items().stream().map(t -> t.taskId()).toList());
        assertEquals(java.util.List.of(later.id()), secondPage.items().stream().map(t -> t.taskId()).toList());
        assertEquals(c.getCenterName(), firstPage.items().get(0).centerName());
    }

    private CrmContact setFollowUp(CrmContact c, LocalDateTime at) {
        CrmContact fresh = contactRepository.findById(c.getId()).orElseThrow();
        fresh.setNextFollowUpAt(at);
        return contactRepository.save(fresh);
    }
}
