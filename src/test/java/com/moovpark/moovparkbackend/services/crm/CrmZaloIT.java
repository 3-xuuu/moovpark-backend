package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.integration.zalo.ZaloGateway;
import com.moovpark.moovparkbackend.integration.zalo.ZaloGatewayException;
import com.moovpark.moovparkbackend.integration.zalo.ZaloOAuthClient;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.ZaloTokenRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Zalo OA: tin đến → khách + Hộp thư + việc, gửi tin qua outbox trong cửa sổ trả lời, token mã hoá và tự làm mới. */
@SpringBootTest(properties = {"app.crm.scope-enabled=true", "app.crm.zalo.enabled=true", "app.crm.reminders.enabled=false"})
@ActiveProfiles("test")
class CrmZaloIT extends CrmScopeTestSupport {

    private static final ObjectMapper JSON = new ObjectMapper();

    @MockBean ZaloGateway zaloGateway;
    @MockBean ZaloOAuthClient oauthClient;
    @MockBean com.moovpark.moovparkbackend.services.EmailService emailService;
    @Autowired CrmZaloInboundService inboundService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmZaloService zaloService;
    @Autowired ZaloTokenService tokenService;
    @Autowired ZaloTokenRepository tokenRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmInboxService inboxService;

    private static String event(String name, String senderId, String msgId, String text) {
        return "{\"app_id\":\"a\",\"event_name\":\"" + name + "\",\"timestamp\":\"" + System.currentTimeMillis()
                + "\",\"sender\":{\"id\":\"" + senderId + "\"},\"recipient\":{\"id\":\"oa\"},\"message\":{\"msg_id\":\"" + msgId
                + "\",\"text\":\"" + text + "\"}}";
    }

    private CrmZaloInboundService.Outcome receive(String json) throws Exception {
        return inboundService.handle(JSON.readTree(json));
    }

    private CrmContact byZalo(String id) {
        return contactRepository.findByZaloUserId(id).orElseThrow();
    }

    private String zid() {
        return "z" + uid();
    }

    @Test
    @DisplayName("Tin Zalo từ người lạ tạo khách (email giả, chưa xác minh), ghi tin kênh ZALO và mở việc Trả lời khách (Zalo) cho người được chia")
    void strangerCreatesContactMessageAndTask() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        territory(rep, "VN", UserRole.SYSTEM_SALES, false);
        String id = zid();

        assertEquals(CrmZaloInboundService.Outcome.APPLIED, receive(event("user_send_text", id, "m-" + uid(), "Cho mình hỏi học phí")));

        CrmContact c = byZalo(id);
        assertTrue(c.getEmail().endsWith("@zalo.invalid"));
        assertTrue(contactService.detail(c.getId()).tags().contains(CrmZaloInboundService.UNVERIFIED_TAG));
        CrmMessage m = messageRepository.findAll().stream().filter(x -> x.getContactId().equals(c.getId())).findFirst().orElseThrow();
        assertEquals("ZALO", m.getChannel());
        assertEquals("Cho mình hỏi học phí", m.getTextBody());
        assertNotNull(c.getLastRepliedAt());
        if (c.getOwnerUserId() != null) {
            assertEquals("ZALO", jdbc.queryForObject("SELECT type FROM crm_tasks WHERE source = 'REPLY' AND source_message_id = ?", String.class, m.getId()));
        }
    }

    @Test
    @DisplayName("Cùng msg_id gửi lại chỉ ghi một lần; khách đã có id Zalo được khớp, không tạo khách thứ hai; sự kiện khác tin chữ bị bỏ qua")
    void dedupeKnownContactAndIgnoredEvents() throws Exception {
        String id = zid();
        String msg = "m-" + uid();
        receive(event("user_send_text", id, msg, "một"));
        Integer contactId = byZalo(id).getId();

        assertEquals(CrmZaloInboundService.Outcome.DUPLICATE, receive(event("user_send_text", id, msg, "một")));
        assertEquals(CrmZaloInboundService.Outcome.APPLIED, receive(event("user_send_text", id, "m-" + uid(), "hai")));
        assertEquals(contactId, byZalo(id).getId());
        assertEquals(2L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(contactId)).count());

        assertEquals(CrmZaloInboundService.Outcome.IGNORED, receive(event("follow", id, "m-" + uid(), "x")));
        assertEquals(CrmZaloInboundService.Outcome.IGNORED, receive(event("user_send_text", id, "m-" + uid(), "  ")));
    }

    @Test
    @DisplayName("Gắn id Zalo vào khách đã có: tin đến sau đó khớp đúng khách; id đã thuộc khách khác thì 409; gỡ bằng id trống")
    void linkExistingContact() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer a = contactService.create(new CreateContact("zl-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        Integer b = contactService.create(new CreateContact("zl-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        String id = zid();

        zaloService.link(a, id, rep.getId());
        assertEquals(a, byZalo(id).getId());
        assertThrows(ConflictException.class, () -> zaloService.link(b, id, rep.getId()));
        assertEquals(CrmZaloInboundService.Outcome.APPLIED, receive(event("user_send_text", id, "m-" + uid(), "chào")));
        assertEquals(1L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(a) && "ZALO".equals(x.getChannel())).count());

        zaloService.link(a, "", rep.getId());
        assertTrue(contactRepository.findByZaloUserId(id).isEmpty());
        assertThrows(BusinessException.class, () -> zaloService.link(a, "có dấu cách!", rep.getId()));
    }

    @Test
    @DisplayName("Nhắn Zalo: cần id Zalo và còn trong cửa sổ trả lời; hợp lệ thì xếp hàng, outbox gửi qua gateway và ghi SENT")
    void replyWithinWindowIsSentThroughOutbox() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        Integer noZalo = contactService.create(new CreateContact("zl-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();
        assertEquals("CRM_ZALO_NOT_LINKED", assertThrows(BusinessException.class, () -> messageService.queueZalo(noZalo, "chào", null, null, rep.getId())).getErrorCode());

        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào shop"));
        Integer contact = byZalo(id).getId();
        setOwner(contact, rep.getId());

        var queued = messageService.queueZalo(contact, "Dạ em chào anh", "k-" + uid(), null, rep.getId());
        when(zaloGateway.sendText(eq(id), anyString())).thenReturn(new ZaloGateway.SendResult("zmsg-1"));
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();

        CrmMessage sent = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.SENT, sent.getStatus());
        assertEquals("zmsg-1", sent.getProviderId());
        assertEquals("ZALO", sent.getChannel());
        verify(zaloGateway, times(1)).sendText(eq(id), eq("Dạ em chào anh"));
    }

    @Test
    @DisplayName("Quá cửa sổ trả lời (48 giờ sau tin cuối của khách) thì không nhắn được; cửa sổ đóng giữa lúc chờ thì tin bị đóng, không gọi Zalo")
    void windowClosed() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào"));
        Integer contact = byZalo(id).getId();
        jdbc.update("UPDATE crm_messages SET sent_at = ?, created_at = ? WHERE contact_id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusHours(49)), Timestamp.valueOf(LocalDateTime.now().minusHours(49)), contact);

        assertEquals("CRM_ZALO_WINDOW_CLOSED", assertThrows(BusinessException.class,
                () -> messageService.queueZalo(contact, "trễ rồi", null, null, rep.getId())).getErrorCode());

        // Còn cửa sổ lúc xếp hàng, đóng lúc gửi.
        String id2 = zid();
        receive(event("user_send_text", id2, "m-" + uid(), "chào"));
        Integer c2 = byZalo(id2).getId();
        var queued = messageService.queueZalo(c2, "hẹn", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET sent_at = ?, created_at = ? WHERE contact_id = ? AND channel = 'ZALO' AND direction = 'IN'",
                Timestamp.valueOf(LocalDateTime.now().minusHours(50)), Timestamp.valueOf(LocalDateTime.now().minusHours(50)), c2);
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();

        assertEquals(CrmMessageStatus.FAILED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
        verify(zaloGateway, never()).sendText(eq(id2), anyString());
    }

    @Test
    @DisplayName("Lỗi tạm của Zalo thì thử lại, lỗi cứng thì FAILED ngay")
    void gatewayFailures() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào"));
        Integer contact = byZalo(id).getId();
        when(zaloGateway.sendText(eq(id), anyString())).thenThrow(new ZaloGatewayException("mạng", true));
        var queued = messageService.queueZalo(contact, "thử", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();
        CrmMessage retry = messageRepository.findById(queued.messageId()).orElseThrow();
        assertEquals(CrmMessageStatus.QUEUED, retry.getStatus());
        assertNotNull(retry.getNextAttemptAt());

        when(zaloGateway.sendText(eq(id), anyString())).thenThrow(new ZaloGatewayException("sai id", false));
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL WHERE id = ?", queued.messageId());
        outboxService.processOutbox();
        assertEquals(CrmMessageStatus.FAILED, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Khách chỉ có Zalo (email giả) không gửi được thư email")
    void emailBlockedForZaloOnlyContact() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào"));
        Integer contact = byZalo(id).getId();

        assertEquals("CRM_CONTACT_NO_EMAIL", assertThrows(BusinessException.class, () -> messageService.queueOneToOne(contact,
                new com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage(null, "Chào", "Nội dung"), rep.getId())).getErrorCode());
    }

    @Test
    @DisplayName("Tin đã được Zalo nhận (có providerId) nhưng chưa ghi SENT chỉ được ghi nốt, không gửi lại lần hai")
    void alreadySentMessageIsNeverResent() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào"));
        Integer contact = byZalo(id).getId();
        var queued = messageService.queueZalo(contact, "đã đi rồi", null, null, rep.getId());
        jdbc.update("UPDATE crm_messages SET next_attempt_at = NULL, provider_id = 'zmsg-da-di' WHERE id = ?", queued.messageId());

        outboxService.processOutbox();

        assertEquals(CrmMessageStatus.SENT, messageRepository.findById(queued.messageId()).orElseThrow().getStatus());
        verify(zaloGateway, never()).sendText(anyString(), anyString());
    }

    @Test
    @DisplayName("Gắn id Zalo của một khách lạ vào khách thật: id, tin và việc chuyển sang khách thật, khách lạ hết giữ id")
    void linkAdoptsStrangerHistory() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "tôi là khách cũ"));
        Integer stranger = byZalo(id).getId();
        setOwner(stranger, rep.getId());
        Integer real = contactService.create(new CreateContact("zl-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "test")).id();

        zaloService.link(real, id, rep.getId());

        assertEquals(real, byZalo(id).getId());
        assertNull(contactRepository.findById(stranger).orElseThrow().getZaloUserId());
        assertEquals(1L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(real) && "ZALO".equals(x.getChannel())).count());
        assertEquals(0L, messageRepository.findAll().stream().filter(x -> x.getContactId().equals(stranger) && "ZALO".equals(x.getChannel())).count());
    }

    @Test
    @DisplayName("Hộp thư đánh dấu người lạ Zalo là chưa xác minh")
    void zaloStrangerIsUnverifiedInInbox() throws Exception {
        User rep = user("Rep", UserRole.SYSTEM_SALES);
        String id = zid();
        receive(event("user_send_text", id, "m-" + uid(), "chào"));
        setOwner(byZalo(id).getId(), rep.getId());

        var rows = inboxService.list(rep, guard.scopeOf(rep), "mine", null, "open", 0, 20).items();

        assertEquals(1, rows.size());
        assertTrue(rows.get(0).unverified());
        assertEquals("ZALO", rows.get(0).channel());
    }

    @Test
    @DisplayName("Đặt token mới tính lại hạn refresh; markStale ép lần dùng sau làm mới")
    void storeResetsRefreshExpiryAndMarkStaleForcesRefresh() {
        tokenService.store("a1-" + uid(), "r1", 3600, null);
        assertNotNull(tokenService.status().refreshExpiresAt());

        tokenService.markStale();
        when(oauthClient.refresh("r1")).thenReturn(new ZaloOAuthClient.Tokens("a2", "r2", Instant.now().plusSeconds(3600), null));
        assertEquals("a2", tokenService.accessToken());
    }

    @Test
    @DisplayName("Token OA lưu mã hoá trong DB, còn hạn thì dùng luôn, sắp hết hạn thì làm mới và lưu cặp token mới xoay vòng")
    void tokensAreEncryptedAndRefreshed() {
        tokenService.store("access-plain-" + uid(), "refresh-old", 3600, null);
        String raw = jdbc.queryForObject("SELECT access_token FROM crm_zalo_tokens WHERE id = 1", String.class);
        assertFalse(raw.startsWith("access-plain-"), "token phải được mã hoá khi lưu");

        String current = tokenService.accessToken();
        assertTrue(current.startsWith("access-plain-"));
        verify(oauthClient, never()).refresh(anyString());

        // Sắp hết hạn: làm mới và lưu cặp mới.
        jdbc.update("UPDATE crm_zalo_tokens SET access_expires_at = ? WHERE id = 1", Timestamp.valueOf(LocalDateTime.now().plusMinutes(2)));
        when(oauthClient.refresh("refresh-old")).thenReturn(new ZaloOAuthClient.Tokens("access-new", "refresh-new",
                Instant.now().plusSeconds(3600), Instant.now().plusSeconds(86_400)));
        assertEquals("access-new", tokenService.accessToken());
        var saved = tokenRepository.findById((short) 1).orElseThrow();
        assertEquals("refresh-new", saved.getRefreshToken());
        verify(oauthClient, times(1)).refresh("refresh-old");
        assertEquals("access-new", tokenService.accessToken(), "token mới còn hạn: không làm mới lần nữa");
        verify(oauthClient, times(1)).refresh(anyString());
        assertTrue(tokenService.status().connected());
    }
}
