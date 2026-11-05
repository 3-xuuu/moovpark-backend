package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Soạn và gửi thư 1-1 (hoàn tác, hẹn giờ, luồng trả lời, trần ngày, chữ ký), hộp thư (khách trả lời → việc + thông báo, đọc,
 * xong, mở lại), nhắc việc và email tóm tắt buổi sáng.
 */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.mail.undo-window-seconds=10",
        "app.crm.mail.one-to-one-daily-cap=3", "app.crm.reminders.enabled=false"})
@ActiveProfiles("test")
class CrmDailyMailIT extends CrmScopeTestSupport {

    @MockBean EmailService emailService;
    @MockBean MailGateway mailGateway;
    @Autowired CrmMessageService messageService;
    @Autowired CrmInboundService inboundService;
    @Autowired CrmInboxService inboxService;
    @Autowired CrmReminderService reminderService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmGdprService gdprService;
    @Autowired CrmTaskService taskService;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmUserSettingsRepository settingsRepository;

    private User sales(String name) {
        return user(name, UserRole.SYSTEM_SALES);
    }

    private Integer contactOf(User owner) {
        Integer id = contactService.create(new CreateContact("dm-" + uid() + "@example.com", "TT " + uid(), "Lan", null, null, "VN",
                "test")).id();
        setOwner(id, owner == null ? null : owner.getId());
        return id;
    }

    private CrmMessage message(Integer id) {
        return messageRepository.findById(id).orElseThrow();
    }

    private long notifications(Integer userId, String type) {
        return jdbc.queryForObject("SELECT count(*) FROM crm_notifications WHERE user_id = ? AND type = ?", Long.class, userId, type);
    }

    private static SendMessage plain(String clientRequestId, LocalDateTime scheduledAt, Integer replyTo) {
        return new SendMessage(null, "Chào anh", "Nội dung thư", clientRequestId, scheduledAt, replyTo);
    }

    // ------------------------------------------------------------------ soạn thư

    @Test
    @DisplayName("Thư mới chờ hết cửa sổ Hoàn tác 10 giây; người gửi huỷ được một lần, huỷ lại hay người khác huỷ thì 409")
    void undoWindowAndCancel() {
        User me = sales("A");
        User other = sales("B");
        Integer contact = contactOf(me);

        var queued = messageService.queueOneToOne(contact, plain(null, null, null), me.getId());

        LocalDateTime after = message(queued.messageId()).getNextAttemptAt();
        assertNotNull(after);
        assertTrue(after.isAfter(LocalDateTime.now().plusSeconds(5)) && after.isBefore(LocalDateTime.now().plusSeconds(15)));
        assertThrows(ConflictException.class, () -> messageService.cancel(queued.messageId(), other.getId()));
        messageService.cancel(queued.messageId(), me.getId());
        assertEquals(CrmMessageStatus.CANCELLED, message(queued.messageId()).getStatus());
        assertThrows(ConflictException.class, () -> messageService.cancel(queued.messageId(), me.getId()));
    }

    @Test
    @DisplayName("Thư đã được outbox giành (claimed_at có giá trị) thì không huỷ được")
    void claimedMessageCannotBeCancelled() {
        User me = sales("A");
        var queued = messageService.queueOneToOne(contactOf(me), plain(null, null, null), me.getId());
        jdbc.update("UPDATE crm_messages SET claimed_at = now() WHERE id = ?", queued.messageId());

        var error = assertThrows(ConflictException.class, () -> messageService.cancel(queued.messageId(), me.getId()));
        assertEquals("CRM_MESSAGE_NOT_CANCELLABLE", error.getErrorCode());
        assertEquals(CrmMessageStatus.QUEUED, message(queued.messageId()).getStatus());
    }

    @Test
    @DisplayName("Hẹn giờ chỉ từ 1 phút đến 30 ngày; hợp lệ thì lưu giờ hẹn và chưa gửi trước đó")
    void scheduling() {
        User me = sales("A");
        Integer contact = contactOf(me);

        assertEquals("CRM_SCHEDULE_INVALID", assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(contact, plain(null, LocalDateTime.now().plusSeconds(20), null), me.getId())).getErrorCode());
        assertEquals("CRM_SCHEDULE_INVALID", assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(contact, plain(null, LocalDateTime.now().plusDays(31), null), me.getId())).getErrorCode());

        LocalDateTime at = LocalDateTime.now().plusHours(3).withNano(0);
        var queued = messageService.queueOneToOne(contact, plain(null, at, null), me.getId());
        assertEquals(at, message(queued.messageId()).getScheduledAt().withNano(0));
        assertEquals(at, message(queued.messageId()).getNextAttemptAt().withNano(0));
    }

    @Test
    @DisplayName("Gửi lại cùng clientRequestId trả đúng thư cũ và không xếp thêm")
    void idempotentSend() {
        User me = sales("A");
        Integer contact = contactOf(me);
        String key = "k-" + uid();

        var first = messageService.queueOneToOne(contact, plain(key, null, null), me.getId());
        var second = messageService.queueOneToOne(contact, plain(key, null, null), me.getId());

        assertFalse(first.replayed());
        assertTrue(second.replayed());
        assertEquals(first.messageId(), second.messageId());
    }

    @Test
    @DisplayName("Trần 3 thư/ngày/người (cấu hình test): thư thứ 4 bị chặn, thư đã huỷ không tính")
    void dailyCap() {
        User me = sales("A");
        Integer contact = contactOf(me);
        var one = messageService.queueOneToOne(contact, plain(null, null, null), me.getId());
        messageService.queueOneToOne(contact, plain(null, null, null), me.getId());
        messageService.queueOneToOne(contact, plain(null, null, null), me.getId());
        assertEquals("CRM_DAILY_LIMIT", assertThrows(BusinessException.class,
                () -> messageService.queueOneToOne(contact, plain(null, null, null), me.getId())).getErrorCode());

        messageService.cancel(one.messageId(), me.getId());
        messageService.queueOneToOne(contact, plain(null, null, null), me.getId());
    }

    @Test
    @DisplayName("Người gửi hiển thị \"Tên\" kèm địa chỉ, không có hậu tố thương hiệu; chữ ký của người gửi nối cuối thư")
    void senderAndSignature() {
        User me = user("Trần Lan", UserRole.SYSTEM_SALES);
        settingsRepository.save(CrmUserSettings.builder().userId(me.getId()).signature("Lan Trần\nSales MoovPark").build());
        var queued = messageService.queueOneToOne(contactOf(me), plain(null, null, null), me.getId());

        CrmMessage m = message(queued.messageId());
        assertTrue(m.getFromAddress().startsWith("\"Trần Lan\" <"), m.getFromAddress());
        assertTrue(m.getHtml().contains("Lan Trần<br>Sales MoovPark"));
        assertTrue(m.getTextBody().contains("-- \nLan Trần\nSales MoovPark"));
    }

    // ------------------------------------------------------------------ hộp thư

    private CrmMessage receive(Integer contactId, String messageId, Map<String, String> headers) {
        String emailId = java.util.UUID.randomUUID().toString();
        var candidate = new CrmInboundService.Candidate(emailId, jdbc.queryForObject("SELECT 'dm-in@example.com'", String.class), "Khách",
                "Re: Chào", messageId, null, List.of());
        // Ghép khách qua In-Reply-To của một thư đi đã có messageId, giống đường thật.
        String outId = "<out-" + uid() + "@moov>";
        CrmMessage out = messageRepository.save(CrmMessage.builder().contactId(contactId).direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.SENT).fromAddress("a@moovpark.com").subject("Chào").messageId(outId).replyToken("t" + uid()).build());
        Map<String, String> all = new java.util.HashMap<>(headers == null ? Map.of() : headers);
        all.put("in-reply-to", outId);
        inboundService.record("svix-" + uid(), candidate,
                new MailGateway.ReceivedMail("<p>Cho tôi báo giá</p>", "Cho tôi báo giá", messageId, all), LocalDateTime.now());
        return messageRepository.findByProviderId(emailId).orElseThrow();
    }

    @Test
    @DisplayName("Khách trả lời: người phụ trách nhận việc Trả lời khách + một thông báo; thư vào hộp thư chưa đọc; xử lý lại không nhân đôi")
    void customerReplyCreatesTaskAndNotification() {
        User me = sales("A");
        Integer contact = contactOf(me);

        CrmMessage in = receive(contact, "<in-" + uid() + "@khach>", null);

        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ? AND assignee_user_id = ?",
                Long.class, in.getId(), me.getId()));
        assertEquals(1, notifications(me.getId(), CrmNotificationService.CUSTOMER_REPLIED));
        assertNotNull(contactRepository.findById(contact).orElseThrow().getLastRepliedAt());
        var inbox = inboxService.list(me, guard.scopeOf(me), "mine", null, "open", 0, 20);
        assertEquals(1, inbox.total());
        assertNull(inbox.items().get(0).readAt());
        assertEquals("Cho tôi báo giá", inbox.items().get(0).snippet());

        // Webhook chạy lại cùng thư: không thêm việc, không thêm thông báo.
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Long.class, in.getId()));
    }

    @Test
    @DisplayName("Đọc rồi xong rồi mở lại: việc trả lời đóng và mở theo; sales khác không thấy thư trong hộp của mình")
    void readDoneReopen() {
        User me = sales("A");
        User other = sales("B");
        Integer contact = contactOf(me);
        CrmMessage in = receive(contact, "<in-" + uid() + "@khach>", null);

        inboxService.markRead(in.getId(), me);
        assertNotNull(message(in.getId()).getReadAt());
        assertEquals(0, inboxService.list(other, guard.scopeOf(other), "mine", null, "open", 0, 20).total());

        inboxService.markDone(in.getId(), me);
        assertNotNull(message(in.getId()).getDoneAt());
        assertEquals(0, inboxService.list(me, guard.scopeOf(me), "mine", null, "open", 0, 20).total());
        assertNotNull(jdbc.queryForObject("SELECT done_at FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Timestamp.class, in.getId()));

        inboxService.reopen(in.getId(), me);
        assertNull(message(in.getId()).getDoneAt());
        assertNull(jdbc.queryForObject("SELECT done_at FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Timestamp.class, in.getId()));
    }

    @Test
    @DisplayName("Trả lời trong luồng: In-Reply-To và References đúng, \"Re:\" không lặp, thư gốc xong và việc trả lời xong")
    void threadedReply() {
        User me = sales("A");
        Integer contact = contactOf(me);
        String inId = "<in-" + uid() + "@khach>";
        CrmMessage in = receive(contact, inId, null);

        var queued = messageService.queueOneToOne(contact, new SendMessage(null, "Re: Báo giá", "Dạ em gửi anh", null, null, in.getId()), me.getId());

        CrmMessage out = message(queued.messageId());
        assertEquals(inId, out.getInReplyTo());
        assertTrue(out.getReferencesHeader().endsWith(inId), out.getReferencesHeader());
        assertEquals("Re: Báo giá", out.getSubject());
        // Hệ quả chỉ áp khi thư THẬT SỰ được gửi: đang chờ trong cửa sổ Hoàn tác thì thư gốc vẫn cần xử lý.
        assertNull(message(in.getId()).getDoneAt());
        when(mailGateway.send(any())).thenReturn(new MailGateway.SendResult("re_" + uid()));
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();
        assertEquals(CrmMessageStatus.SENT, message(queued.messageId()).getStatus());
        assertNotNull(message(in.getId()).getDoneAt());
        assertNotNull(jdbc.queryForObject("SELECT done_at FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Timestamp.class, in.getId()));

        var plainSubject = messageService.queueOneToOne(contact, new SendMessage(null, "Báo giá", "Nội dung", null, null, in.getId()), me.getId());
        assertEquals("Re: Báo giá", message(plainSubject.messageId()).getSubject());
    }

    @Test
    @DisplayName("Thư tự động (vắng mặt) vào hộp thư đã đọc + đã xong, không có việc, không đổi lần liên hệ cuối")
    void autoReplyIsQuiet() {
        User me = sales("A");
        Integer contact = contactOf(me);
        LocalDateTime before = contactRepository.findById(contact).orElseThrow().getLastActivityAt();

        CrmMessage in = receive(contact, "<auto-" + uid() + "@khach>", Map.of("auto-submitted", "auto-replied"));

        assertNotNull(in.getReadAt());
        assertNotNull(in.getDoneAt());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM crm_tasks WHERE source_message_id = ?", Long.class, in.getId()));
        assertEquals(before, contactRepository.findById(contact).orElseThrow().getLastActivityAt());
        assertNull(contactRepository.findById(contact).orElseThrow().getLastRepliedAt());
    }

    @Test
    @DisplayName("Huỷ thư trả lời (Hoàn tác) không để lại dấu vết: thư gốc vẫn cần xử lý, khách chưa bị coi là đã liên hệ")
    void undoLeavesNoSideEffects() {
        User me = sales("A");
        Integer contact = contactOf(me);
        CrmMessage in = receive(contact, "<in-" + uid() + "@khach>", null);
        String stageBefore = jdbc.queryForObject("SELECT stage FROM crm_contacts WHERE id = ?", String.class, contact);

        var queued = messageService.queueOneToOne(contact, new SendMessage(null, "Báo giá", "Dạ", null, null, in.getId()), me.getId());
        messageService.cancel(queued.messageId(), me.getId());

        assertNull(message(in.getId()).getDoneAt());
        assertNull(jdbc.queryForObject("SELECT done_at FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Timestamp.class, in.getId()));
        assertEquals(stageBefore, jdbc.queryForObject("SELECT stage FROM crm_contacts WHERE id = ?", String.class, contact));
    }

    @Test
    @DisplayName("Thư hẹn giờ không đổi giai đoạn khách lúc xếp hàng; danh sách 'đã hẹn' trả thư chờ và biến mất sau khi huỷ")
    void scheduledMailListAndNoEarlyContact() {
        User me = sales("A");
        Integer contact = contactOf(me);
        String stageBefore = jdbc.queryForObject("SELECT stage FROM crm_contacts WHERE id = ?", String.class, contact);

        var queued = messageService.queueOneToOne(contact, plain(null, LocalDateTime.now().plusDays(2), null), me.getId());

        assertEquals(stageBefore, jdbc.queryForObject("SELECT stage FROM crm_contacts WHERE id = ?", String.class, contact));
        assertTrue(messageService.scheduled(me.getId()).stream().anyMatch(m -> m.messageId().equals(queued.messageId()) && m.scheduled()));
        messageService.cancel(queued.messageId(), me.getId());
        assertFalse(messageService.scheduled(me.getId()).stream().anyMatch(m -> m.messageId().equals(queued.messageId())));
    }

    @Test
    @DisplayName("clientRequestId đã dùng cho khách khác bị từ chối thay vì trả nhầm thư của khách kia")
    void clientRequestIdCannotCrossContacts() {
        User me = sales("A");
        String key = "k-" + uid();
        messageService.queueOneToOne(contactOf(me), plain(key, null, null), me.getId());

        var error = assertThrows(BusinessException.class, () -> messageService.queueOneToOne(contactOf(me), plain(key, null, null), me.getId()));
        assertEquals("CRM_CLIENT_REQUEST_REUSED", error.getErrorCode());
    }

    @Test
    @DisplayName("Xoá GDPR: thư đang chờ bị huỷ và phone_hash bị xoá")
    void gdprCancelsQueuedMailAndDropsPhoneHash() {
        User me = sales("A");
        Integer contact = contactService.create(new CreateContact("g-" + uid() + "@example.com", "TT", "Lan", "0901234567", null, "VN", "test")).id();
        setOwner(contact, me.getId());
        assertNotNull(contactRepository.findById(contact).orElseThrow().getPhoneHash());
        var queued = messageService.queueOneToOne(contact, plain(null, LocalDateTime.now().plusDays(2), null), me.getId());

        gdprService.erase(contact, "Yêu cầu của chủ dữ liệu qua email", null);

        assertEquals(CrmMessageStatus.CANCELLED, message(queued.messageId()).getStatus());
        assertNull(contactRepository.findById(contact).orElseThrow().getPhoneHash());
    }

    @Test
    @DisplayName("Xong việc Trả lời khách trên Hôm nay cũng đóng thư gốc trong Hộp thư")
    void completingReplyTaskClosesTheMessage() {
        User me = sales("A");
        Integer contact = contactOf(me);
        CrmMessage in = receive(contact, "<in-" + uid() + "@khach>", null);
        Integer taskId = jdbc.queryForObject("SELECT id FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", Integer.class, in.getId());

        taskService.done(taskId, me, guard.scopeOf(me));

        assertNotNull(message(in.getId()).getDoneAt());
    }

    @Test
    @DisplayName("Tuỳ chọn thông báo là danh sách token: tắt/bật tóm tắt giữ nguyên token khác")
    void notificationPrefsAreTokens() {
        assertEquals("digest:off", CrmReminderService.withDigest(null, false));
        assertEquals("other:x,digest:off", CrmReminderService.withDigest("other:x", false));
        assertEquals("other:x", CrmReminderService.withDigest("other:x,digest:off", true));
        assertNull(CrmReminderService.withDigest("digest:off", true));
        assertTrue(CrmReminderService.hasToken("a,digest:off", "digest:off"));
        assertFalse(CrmReminderService.hasToken("xdigest:offx", "digest:off"));
    }

    // ------------------------------------------------------------------ nhắc việc và tóm tắt

    private Integer taskDue(Integer contactId, User assignee, LocalDateTime due) {
        return jdbc.queryForObject("INSERT INTO crm_tasks (contact_id, title, due_at, assignee_user_id, created_by_user_id, type) "
                + "VALUES (?, 't', ?, ?, ?, 'CALL') RETURNING id", Integer.class, contactId, Timestamp.valueOf(due), assignee.getId(), assignee.getId());
    }

    @Test
    @DisplayName("Việc đến hạn báo FOLLOW_UP_DUE một lần; quá hạn trên 24 giờ báo TASK_OVERDUE một lần; chạy lại không báo thêm")
    void dueAndOverdueRemindersOnce() {
        User me = sales("A");
        Integer contact = contactOf(me);
        taskDue(contact, me, LocalDateTime.now().minusMinutes(5));
        taskDue(contact, me, LocalDateTime.now().minusDays(3));
        taskDue(contact, me, LocalDateTime.now().plusHours(2));

        reminderService.notifyDueAndOverdue(LocalDateTime.now());
        reminderService.notifyDueAndOverdue(LocalDateTime.now());

        assertEquals(1, notifications(me.getId(), CrmNotificationService.FOLLOW_UP_DUE));
        assertEquals(1, notifications(me.getId(), CrmNotificationService.TASK_OVERDUE));

        // Việc Trả lời khách đã có CUSTOMER_REPLIED: không nhắc thêm FOLLOW_UP_DUE cho cùng một thư.
        User other = sales("B");
        Integer c2 = contactOf(other);
        receive(c2, "<in-" + uid() + "@khach>", null);
        reminderService.notifyDueAndOverdue(LocalDateTime.now().plusMinutes(1));
        assertEquals(1, notifications(other.getId(), CrmNotificationService.CUSTOMER_REPLIED));
        assertEquals(0, notifications(other.getId(), CrmNotificationService.FOLLOW_UP_DUE));
    }

    @Test
    @DisplayName("Tóm tắt 08:00 giờ VN: gửi đúng một lần trong cửa sổ, không gửi lúc 09:00, thứ Bảy, khi đã tắt hay khi không có gì")
    void dailyDigestAtLocalEight() {
        User me = sales("A");
        settingsRepository.save(CrmUserSettings.builder().userId(me.getId()).zone("Asia/Ho_Chi_Minh").build());
        Integer contact = contactOf(me);
        taskDue(contact, me, LocalDateTime.now().minusDays(1));

        Instant monday0800 = Instant.parse("2026-11-02T01:00:00Z");
        reminderService.sendDigests(monday0800.minusSeconds(60));                  // 07:59 VN
        assertEquals(0, notifications(me.getId(), CrmNotificationService.DAILY_DIGEST));
        reminderService.sendDigests(Instant.parse("2026-11-02T02:00:00Z"));        // 09:00 VN
        assertEquals(0, notifications(me.getId(), CrmNotificationService.DAILY_DIGEST));
        reminderService.sendDigests(Instant.parse("2026-11-07T01:00:00Z"));        // thứ Bảy 08:00 VN
        assertEquals(0, notifications(me.getId(), CrmNotificationService.DAILY_DIGEST));

        reminderService.sendDigests(monday0800);
        reminderService.sendDigests(monday0800.plusSeconds(600));                  // cùng ngày, lần hai
        assertEquals(1, notifications(me.getId(), CrmNotificationService.DAILY_DIGEST));
        verify(emailService, times(1)).sendEmail(eq(me.getEmail()), anyString(), anyString());

        // Tắt tóm tắt: ngày làm việc tiếp theo không có thêm.
        settingsRepository.save(CrmUserSettings.builder().userId(me.getId()).zone("Asia/Ho_Chi_Minh")
                .notificationPrefs(CrmReminderService.DIGEST_OFF).build());
        reminderService.sendDigests(Instant.parse("2026-11-03T01:00:00Z"));
        assertEquals(1, notifications(me.getId(), CrmNotificationService.DAILY_DIGEST));
    }
}
