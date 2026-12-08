package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGateway.ReceivedMail;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Nhận thư khách trả lời qua webhook {@code email.received}: ghép đúng khách, lọc HTML, chống xử lý hai lần,
 * thư tự động không tính điểm, người lạ thành khách "chưa xác minh", và không lưu email vào payload.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmInboundIT {

    private static final String DOMAIN = "reply.moovpark.com";

    @Autowired CrmContactService contactService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmActivityService activityService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmEventRepository eventRepository;
    @Autowired CrmReplyAliasService replyAliases;

    @MockBean MailGateway mailGateway;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private static String freshEmail() {
        return "tra-loi-" + uid() + "@example.com";
    }

    private CrmContact newContact(String email) {
        var d = contactService.create(new CreateContact(email, "TT " + uid(), "Lan", null, "Hà Nội", "VN", "test"));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    /** Gửi thật một thư 1-1 để có reply token và providerId như production. */
    private CrmMessage sentOut(CrmContact c) {
        when(mailGateway.send(any())).thenReturn(new MailGateway.SendResult("re_out_" + uid()));
        var queued = messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chào", "Nội dung"), 1);
        outboxService.processOutbox();
        return messageRepository.findById(queued.messageId()).orElseThrow();
    }

    private static String receivedPayload(String emailId, String from, String to) {
        return "{\"type\":\"email.received\",\"created_at\":\"2026-10-28T05:00:00.000Z\",\"data\":{\"email_id\":\"" + emailId
                + "\",\"from\":\"" + from + "\",\"to\":[\"" + to + "\"],\"subject\":\"Re: Chào\","
                + "\"message_id\":\"<in-" + uid() + "@mail.example>\",\"attachments\":[{\"id\":\"a1\",\"filename\":\"bao-gia.pdf\"}]}}";
    }

    private static ReceivedMail mail(String html, String text, Map<String, String> headers) {
        return new ReceivedMail(html, text, null, headers);
    }

    private static String newEmailId() {
        return UUID.randomUUID().toString();
    }

    private List<CrmMessage> incoming(CrmContact c) {
        return messageRepository.findByContactIdOrderByCreatedAtDesc(c.getId()).stream()
                .filter(m -> m.getDirection() == CrmMessageDirection.IN).toList();
    }

    @Test
    @DisplayName("Trả lời qua token: thư vào đúng hồ sơ, HTML bị lọc, điểm +20, payload sự kiện không chứa email")
    void replyByTokenLandsInRightContact() {
        CrmContact c = newContact(freshEmail());
        CrmMessage out = sentOut(c);
        String emailId = newEmailId();
        String svix = "msg_" + uid();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail(
                "<p onclick=\"x()\">Cho em xin báo giá</p><script>alert(1)</script><img src=\"https://t/p.gif\">", null, Map.of()));

        var result = webhookService.handle(svix, receivedPayload(emailId, "Chị Lan <lan@khac.vn>", "r+" + out.getReplyToken() + "@" + DOMAIN));

        assertEquals(CrmWebhookService.Outcome.APPLIED, result);
        CrmMessage in = incoming(c).get(0);
        assertEquals(c.getId(), in.getContactId());
        assertFalse(in.getHtml().contains("<script") || in.getHtml().contains("onclick") || in.getHtml().contains("<img"), in.getHtml());
        assertTrue(in.getTextBody().contains("Cho em xin báo giá"));
        assertTrue(in.getTextBody().contains("bao-gia.pdf"), "tên file đính kèm được ghi lại dạng chữ");
        assertEquals(20, contactRepository.findById(c.getId()).orElseThrow().getScore());
        String payload = eventRepository.findByContactIdOrderByOccurredAtDesc(c.getId()).get(0).getPayload();
        assertFalse(payload.contains("@"), "payload sự kiện không được chứa địa chỉ email: " + payload);
        assertEquals(CrmWebhookService.Outcome.DUPLICATE, webhookService.handle(svix, receivedPayload(emailId, "x@y.vn", "r+" + out.getReplyToken() + "@" + DOMAIN)));
        assertEquals(CrmWebhookService.Outcome.DUPLICATE, webhookService.handle("msg_" + uid(), receivedPayload(emailId, "x@y.vn", "r+" + out.getReplyToken() + "@" + DOMAIN)),
                "cùng thư đến nhưng svix-id khác vẫn không lưu hai lần");
        assertEquals(1, incoming(c).size());
    }

    @Test
    @DisplayName("Mất token: ghép qua In-Reply-To khớp Message-ID thư ta gửi (Message-ID lấy từ webhook delivered)")
    void replyMatchedByInReplyTo() {
        CrmContact c = newContact(freshEmail());
        CrmMessage out = sentOut(c);
        String messageId = "<out-" + uid() + "@resend.example>";
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.delivered\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + out.getProviderId() + "\",\"message_id\":\"" + messageId + "\"}}");
        assertEquals(messageId, messageRepository.findById(out.getId()).orElseThrow().getMessageId());

        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>ok</p>", "ok", Map.of("in-reply-to", messageId)));
        webhookService.handle("msg_" + uid(), receivedPayload(emailId, "ai-do@somewhere.vn", "inbox@" + DOMAIN));

        assertEquals(1, incoming(c).size());
        assertEquals(CrmSource.MANUAL, contactRepository.findById(c.getId()).orElseThrow().getSource(), "không tạo khách mới");
    }

    @Test
    @DisplayName("Reply-To thư 1-1 là alias giống người thật (không token); khách trả lời chỉ có References vẫn khớp đúng thư gốc")
    void aliasReplyToAndReferencesMatching() {
        String alias = "sales.test." + uid();
        replyAliases.set(1, alias);
        String contactEmail = freshEmail();
        CrmContact c = newContact(contactEmail);
        CrmMessage out = sentOut(c);

        var sent = org.mockito.ArgumentCaptor.forClass(MailGateway.OutboundMail.class);
        verify(mailGateway, org.mockito.Mockito.atLeastOnce()).send(sent.capture());
        String replyTo = sent.getAllValues().stream().filter(m -> ("crm-msg-" + out.getId()).equals(m.idempotencyKey()))
                .findFirst().orElseThrow().replyTo();
        assertTrue(replyTo.contains("<" + alias + "@" + DOMAIN + ">"), replyTo);
        assertFalse(replyTo.contains("r+"), "không còn token trong Reply-To: " + replyTo);

        String messageId = "<out-" + uid() + "@resend.example>";
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.delivered\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + out.getProviderId() + "\",\"message_id\":\"" + messageId + "\"}}");

        // Người lạ biết Message-ID của ta nhưng không phải khách: References KHÔNG được gắn thư vào hồ sơ khách này.
        String forged = newEmailId();
        when(mailGateway.fetchReceived(forged)).thenReturn(mail("<p>gia mao</p>", "gia mao", Map.of("references", messageId)));
        webhookService.handle("msg_" + uid(), receivedPayload(forged, "ke-la-" + uid() + "@somewhere.vn", alias + "@" + DOMAIN));
        assertEquals(0, incoming(c).size(), "References giả mạo không được vào hồ sơ khách");
        assertNull(messageRepository.findById(out.getId()).orElseThrow().getRepliedAt());

        // Khách thật trả lời tới alias, header chỉ còn References (In-Reply-To trống).
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>ok</p>", "ok",
                Map.of("references", "<xa-" + uid() + "@x> " + messageId)));
        webhookService.handle("msg_" + uid(), receivedPayload(emailId, contactEmail, alias + "@" + DOMAIN));

        assertEquals(1, incoming(c).size());
        assertEquals(CrmSource.MANUAL, contactRepository.findById(c.getId()).orElseThrow().getSource(), "không tạo khách mới");
        assertNotNull(messageRepository.findById(out.getId()).orElseThrow().getRepliedAt(), "thư gốc được đánh dấu đã trả lời");
        assertNotNull(messageRepository.findById(out.getId()).orElseThrow().getOpenedAt(), "đã trả lời thì suy ra đã mở (Phase T)");
    }

    @Test
    @DisplayName("Khớp theo email người gửi với khách đã có")
    void replyMatchedBySenderEmail() {
        String email = freshEmail();
        CrmContact c = newContact(email);
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>Chào</p>", "Chào", Map.of()));

        webhookService.handle("msg_" + uid(), receivedPayload(emailId, "\\\"Chị Lan\\\" <" + email.toUpperCase() + ">", "contact-fwd@" + DOMAIN));

        assertEquals(1, incoming(c).size());
    }

    @Test
    @DisplayName("Người lạ: tạo khách INBOUND chưa xác minh, không nhận chiến dịch")
    void unknownSenderBecomesUnverifiedContact() {
        String email = freshEmail();
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>Tôi muốn mua</p>", "Tôi muốn mua", Map.of()));

        webhookService.handle("msg_" + uid(), receivedPayload(emailId, "Anh Nam <" + email + ">", "sales-fwd@" + DOMAIN));

        CrmContact created = contactRepository.findByEmail(email).orElseThrow();
        assertEquals(CrmSource.INBOUND, created.getSource());
        assertEquals("Anh Nam", created.getContactName());
        var detail = contactService.detail(created.getId());
        assertTrue(detail.tags().contains(CrmInboundService.UNVERIFIED_TAG));
        assertTrue(detail.tags().contains(CrmInquiryService.NO_NEWSLETTER_TAG));
        assertEquals(1, incoming(created).size());
    }

    @Test
    @DisplayName("Thư tự động (vắng mặt, bulk) được lưu nhưng không tính là khách quan tâm")
    void automaticMailDoesNotScore() {
        CrmContact c = newContact(freshEmail());
        CrmMessage out = sentOut(c);
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>Tôi đang nghỉ phép</p>", "Tôi đang nghỉ phép", Map.of("auto-submitted", "auto-replied")));

        webhookService.handle("msg_" + uid(), receivedPayload(emailId, "ai@x.vn", "r+" + out.getReplyToken() + "@" + DOMAIN));

        assertEquals(1, incoming(c).size());
        assertEquals(0, contactRepository.findById(c.getId()).orElseThrow().getScore());
        assertNull(messageRepository.findById(out.getId()).orElseThrow().getOpenedAt(), "thư tự động không phải người mở thư");
    }

    @Test
    @DisplayName("Thư gửi tới địa chỉ ngoài subdomain nhận của CRM bị bỏ qua và không gọi API lấy thư")
    void foreignRecipientIsIgnored() {
        String emailId = newEmailId();

        var result = webhookService.handle("msg_" + uid(), receivedPayload(emailId, "ai@x.vn", "someone@khac-domain.vn"));

        assertEquals(CrmWebhookService.Outcome.IGNORED, result);
        verify(mailGateway, never()).fetchReceived(anyString());
    }

    @Test
    @DisplayName("Người gửi không đọc được và không khớp gì thì bỏ qua, không tạo khách rác")
    void unreadableSenderIsIgnored() {
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<p>x</p>", "x", Map.of()));
        long before = contactRepository.count();

        var result = webhookService.handle("msg_" + uid(), receivedPayload(emailId, "khong co dia chi", "inbox@" + DOMAIN));

        assertEquals(CrmWebhookService.Outcome.IGNORED, result);
        assertEquals(before, contactRepository.count());
    }

    @Test
    @DisplayName("Lấy thư lỗi tạm: ném lỗi để Resend gửi lại webhook, chưa lưu gì; lần sau thành công thì lưu")
    void transientFetchFailureIsRetriable() {
        String email = freshEmail();
        CrmContact c = newContact(email);
        String emailId = newEmailId();
        String svix = "msg_" + uid();
        String payload = receivedPayload(emailId, email, "inbox@" + DOMAIN);
        when(mailGateway.fetchReceived(emailId))
                .thenThrow(new MailGatewayException("Resend HTTP 404", true))
                .thenReturn(mail("<p>lần hai</p>", "lần hai", Map.of()));

        assertThrows(MailGatewayException.class, () -> webhookService.handle(svix, payload));
        assertEquals(0, incoming(c).size());
        assertFalse(eventRepository.existsBySvixId(svix));

        assertEquals(CrmWebhookService.Outcome.APPLIED, webhookService.handle(svix, payload));
        assertEquals(1, incoming(c).size());
    }

    @Test
    @DisplayName("Timeline hiện thư đến dạng chữ thuần kèm id thư; xem nguyên văn trả HTML đã lọc")
    void timelineAndOriginalHtml() {
        String email = freshEmail();
        CrmContact c = newContact(email);
        String emailId = newEmailId();
        when(mailGateway.fetchReceived(emailId)).thenReturn(mail("<b>Đậm</b><script>x</script>", null, Map.of()));
        webhookService.handle("msg_" + uid(), receivedPayload(emailId, email, "inbox@" + DOMAIN));

        var item = activityService.timeline(c.getId(), 0, 100).items().stream().filter(t -> t.kind().equals("MESSAGE_IN")).findFirst().orElseThrow();

        assertNotNull(item.messageId());
        assertFalse(item.detail().contains("<"), "timeline chỉ chứa chữ thuần: " + item.detail());
        String html = activityService.messageHtml(item.messageId());
        assertTrue(html.contains("<b>Đậm</b>"));
        assertFalse(html.contains("<script"));
    }
}
