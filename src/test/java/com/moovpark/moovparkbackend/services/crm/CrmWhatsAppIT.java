package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.integration.whatsapp.WhatsAppGateway;
import com.moovpark.moovparkbackend.integration.whatsapp.WhatsAppGatewayException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** WhatsApp Cloud API: tin đến → khách + Hộp thư + việc, gửi tin qua outbox trong cửa sổ 24 giờ, trạng thái gửi. */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.whatsapp.enabled=true", "app.crm.reminders.enabled=false"})
@ActiveProfiles("test")
class CrmWhatsAppIT extends CrmScopeTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String PHONE_ID = "pn-test";

    @MockBean WhatsAppGateway whatsAppGateway;
    @MockBean com.moovpark.moovparkbackend.services.EmailService emailService;
    @Autowired CrmWhatsAppInboundService inboundService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWhatsAppService whatsAppService;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmInboxService inboxService;

    private static String event(String waId, String msgId, String text) {
        return "{\"object\":\"whatsapp_business_account\",\"entry\":[{\"id\":\"waba\",\"changes\":[{\"field\":\"messages\","
                + "\"value\":{\"messaging_product\":\"whatsapp\",\"metadata\":{\"display_phone_number\":\"84900000000\","
                + "\"phone_number_id\":\"" + PHONE_ID + "\"},\"contacts\":[{\"profile\":{\"name\":\"Lan\"},\"wa_id\":\"" + waId
                + "\"}],\"messages\":[{\"from\":\"" + waId + "\",\"id\":\"" + msgId + "\",\"timestamp\":\""
                + System.currentTimeMillis() / 1000 + "\",\"type\":\"text\",\"text\":{\"body\":\"" + text + "\"}}]}}]}]}";
    }

    private static String status(String msgId, String state) {
        return "{\"object\":\"whatsapp_business_account\",\"entry\":[{\"id\":\"waba\",\"changes\":[{\"field\":\"messages\","
                + "\"value\":{\"messaging_product\":\"whatsapp\",\"metadata\":{\"phone_number_id\":\"" + PHONE_ID + "\"},"
                + "\"statuses\":[{\"id\":\"" + msgId + "\",\"status\":\"" + state + "\",\"timestamp\":\""
                + System.currentTimeMillis() / 1000 + "\"}]}}]}]}";
    }

    private CrmWhatsAppInboundService.Outcome receive(String json) throws Exception {
        return inboundService.handle(JSON.readTree(json));
    }

    private CrmContact byWhatsApp(String id) {
        return contactRepository.findByWhatsAppUserId(id).orElseThrow();
    }

    private static String wid() {
        return "84" + (100000000L + Math.abs(uid().hashCode()) * 1000L);
    }

    @Test
    @DisplayName("Tin WhatsApp từ người lạ tạo khách (email giả, chưa xác minh), ghi tin kênh WHATSAPP và mở việc Trả lời khách")
    void strangerCreatesContactMessageAndTask() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        String id = wid();

        assertEquals(CrmWhatsAppInboundService.Outcome.APPLIED, receive(event(id, "wamid-" + uid(), "Cho mình hỏi học phí")));

        CrmContact c = byWhatsApp(id);
        assertTrue(c.getEmail().endsWith("@whatsapp.invalid"));
        assertTrue(contactService.detail(c.getId()).tags().contains(CrmWhatsAppInboundService.UNVERIFIED_TAG));
        CrmMessage m = messageRepository.findAll().stream().filter(x -> x.getContactId().equals(c.getId())).findFirst().orElseThrow();
        assertEquals("WHATSAPP", m.getChannel());
        assertEquals("Cho mình hỏi học phí", m.getTextBody());
        assertNotNull(c.getLastRepliedAt());
        if (c.getOwnerUserId() != null) {
            assertEquals("WHATSAPP", jdbc.queryForObject("SELECT type FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", String.class, m.getId()));
        }
    }

    @Test
    @DisplayName("Cùng message id gửi lại chỉ ghi một lần; tin không phải chữ bị bỏ qua")
    void dedupeAndIgnoredTypes() throws Exception {
        String id = wid();
        String msg = "wamid-" + uid();
        receive(event(id, msg, "một"));
        Integer contactId = byWhatsApp(id).getId();

        assertEquals(CrmWhatsAppInboundService.Outcome.DUPLICATE, receive(event(id, msg, "một")));
        assertEquals(CrmWhatsAppInboundService.Outcome.APPLIED, receive(event(id, "wamid-" + uid(), "hai")));
        assertEquals(contactId, byWhatsApp(id).getId());
        assertEquals(2L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(contactId)).count());

        String image = "{\"object\":\"whatsapp_business_account\",\"entry\":[{\"changes\":[{\"value\":{\"metadata\":{\"phone_number_id\":\""
                + PHONE_ID + "\"},\"contacts\":[{\"profile\":{\"name\":\"Lan\"},\"wa_id\":\"" + id + "\"}],\"messages\":[{\"from\":\""
                + id + "\",\"id\":\"wamid-img\",\"timestamp\":\"" + System.currentTimeMillis() / 1000
                + "\",\"type\":\"image\",\"image\":{\"id\":\"media\"}}]}}]}]}";
        assertEquals(CrmWhatsAppInboundService.Outcome.IGNORED, receive(image));
    }

    @Test
    @DisplayName("Gắn số WhatsApp vào khách: tin sau đó khớp đúng khách; số đã thuộc khách khác thì 409; gỡ bằng số trống")
    void linkExistingContact() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer a = contactService.create(new CreateContact("wa-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        Integer b = contactService.create(new CreateContact("wa-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        String id = wid();

        whatsAppService.link(a, id, rep);
        assertEquals(a, byWhatsApp(id).getId());
        assertThrows(ConflictException.class, () -> whatsAppService.link(b, id, rep));
        assertEquals(CrmWhatsAppInboundService.Outcome.APPLIED, receive(event(id, "wamid-" + uid(), "chào")));
        assertEquals(1L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(a) && "WHATSAPP".equals(x.getChannel())).count());

        whatsAppService.link(a, "", rep);
        assertTrue(contactRepository.findByWhatsAppUserId(id).isEmpty());
        assertThrows(BusinessException.class, () -> whatsAppService.link(a, "+84 có dấu", rep));
    }

    @Test
    @DisplayName("Nhắn WhatsApp: cần số và còn trong cửa sổ 24 giờ; hợp lệ thì xếp hàng, outbox gửi và ghi SENT")
    void replyWithinWindowIsSentThroughOutbox() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer noWhatsApp = contactService.create(new CreateContact("wa-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        assertEquals("CRM_WHATSAPP_NOT_LINKED",
                assertThrows(BusinessException.class, () -> messageService.queueWhatsApp(noWhatsApp, "chào", null, null, rep.getId())).getErrorCode());

        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào shop"));
        Integer contact = byWhatsApp(id).getId();
        setOwner(contact, rep.getId());

        var queued = messageService.queueWhatsApp(contact, "Dạ em chào anh", "k-" + uid(), null, rep.getId());
        when(whatsAppGateway.sendText(eq(id), anyString())).thenReturn(new WhatsAppGateway.SendResult("wamid-out-1"));
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();

        CrmMessage sent = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.SENT, sent.getStatus());
        assertEquals("wamid-out-1", sent.getProviderId());
        assertEquals("WHATSAPP", sent.getChannel());
        verify(whatsAppGateway, times(1)).sendText(eq(id), eq("Dạ em chào anh"));
    }

    @Test
    @DisplayName("Quá cửa sổ 24 giờ thì không nhắn được; cửa sổ đóng giữa lúc chờ thì tin bị đóng, không gọi Meta")
    void windowClosed() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        Integer contact = byWhatsApp(id).getId();
        jdbc.update("UPDATE crm_messages SET sent_at = ?, created_at = ? WHERE contact_id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusHours(25)), Timestamp.valueOf(LocalDateTime.now().minusHours(25)), contact);

        assertEquals("CRM_WHATSAPP_WINDOW_CLOSED", assertThrows(BusinessException.class,
                () -> messageService.queueWhatsApp(contact, "trễ rồi", null, null, rep.getId())).getErrorCode());

        String id2 = wid();
        receive(event(id2, "wamid-" + uid(), "chào"));
        Integer c2 = byWhatsApp(id2).getId();
        var queued = messageService.queueWhatsApp(c2, "hẹn", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET sent_at = ?, created_at = ? WHERE contact_id = ? AND channel = 'WHATSAPP' AND direction = 'IN'",
                Timestamp.valueOf(LocalDateTime.now().minusHours(30)), Timestamp.valueOf(LocalDateTime.now().minusHours(30)), c2);
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();

        assertEquals(CrmMessageStatus.FAILED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
        verify(whatsAppGateway, never()).sendText(eq(id2), anyString());
    }

    @Test
    @DisplayName("Lỗi tạm của Meta thì thử lại, lỗi cứng thì FAILED ngay")
    void gatewayFailures() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        Integer contact = byWhatsApp(id).getId();
        when(whatsAppGateway.sendText(eq(id), anyString())).thenThrow(new WhatsAppGatewayException("mạng", true));
        var queued = messageService.queueWhatsApp(contact, "thử", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();
        CrmMessage retry = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.QUEUED, retry.getStatus());
        assertNotNull(retry.getNextAttemptAt());

        when(whatsAppGateway.sendText(eq(id), anyString())).thenThrow(new WhatsAppGatewayException("sai số", false));
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();
        assertEquals(CrmMessageStatus.FAILED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Trạng thái delivered/read nâng tin đã gửi; failed đánh dấu FAILED; callback failed muộn không hạ tin đã delivered")
    void statusEventsUpdateOutboundMessage() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        Integer contact = byWhatsApp(id).getId();
        var queued = messageService.queueWhatsApp(contact, "đã đi", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET status = 'SENT', provider_id = 'wamid-status-1', sent_at = now() WHERE id = ?", queued.messageId());

        receive(status("wamid-status-1", "delivered"));
        assertEquals(CrmMessageStatus.DELIVERED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());

        receive(status("wamid-status-1", "failed"));
        assertEquals(CrmMessageStatus.DELIVERED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus(),
                "failed đến muộn không được hạ trạng thái đã giao");

        var second = messageService.queueWhatsApp(contact, "tin hai", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET status = 'SENT', provider_id = 'wamid-status-2', sent_at = now() WHERE id = ?", second.messageId());
        receive(status("wamid-status-2", "failed"));
        assertEquals(CrmMessageStatus.FAILED, messageRepository.findById(second.messageId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Khách chỉ có WhatsApp (email giả) không gửi được thư email")
    void emailBlockedForWhatsAppOnlyContact() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        Integer contact = byWhatsApp(id).getId();

        assertEquals("CRM_CONTACT_NO_EMAIL", assertThrows(BusinessException.class, () -> messageService.queueOneToOne(contact,
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage(null, "Chào", "Nội dung"), rep.getId())).getErrorCode());
    }

    @Test
    @DisplayName("Tin đã được Meta nhận (có providerId) nhưng chưa ghi SENT chỉ được ghi nốt, không gửi lại")
    void alreadySentMessageIsNeverResent() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        Integer contact = byWhatsApp(id).getId();
        var queued = messageService.queueWhatsApp(contact, "đã đi rồi", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL, provider_id = 'wamid-da-di' WHERE id = ?", queued.messageId());

        outboxService.processOutbox();

        assertEquals(CrmMessageStatus.SENT, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
        verify(whatsAppGateway, never()).sendText(anyString(), anyString());
    }

    @Test
    @DisplayName("Gắn số WhatsApp của khách lạ vào khách thật: số, tin và việc chuyển sang khách thật")
    void linkAdoptsStrangerHistory() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "tôi là khách cũ"));
        Integer stranger = byWhatsApp(id).getId();
        setOwner(stranger, rep.getId());
        Integer real = contactService.create(new CreateContact("wa-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();

        whatsAppService.link(real, id, rep);

        assertEquals(real, byWhatsApp(id).getId());
        assertNull(contactRepository.findById(stranger).orElseThrow().getWhatsAppUserId());
        assertEquals(1L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(real) && "WHATSAPP".equals(x.getChannel())).count());
        assertEquals(0L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(stranger) && "WHATSAPP".equals(x.getChannel())).count());
    }

    @Test
    @DisplayName("Hộp thư đánh dấu người lạ WhatsApp là chưa xác minh")
    void whatsAppStrangerIsUnverifiedInInbox() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = wid();
        receive(event(id, "wamid-" + uid(), "chào"));
        setOwner(byWhatsApp(id).getId(), rep.getId());

        var rows = inboxService.list(rep, guard.scopeOf(rep), "mine", null, "open", 0, 20).items();

        assertEquals(1, rows.size());
        assertTrue(rows.get(0).unverified());
        assertEquals("WHATSAPP", rows.get(0).channel());
    }
}
