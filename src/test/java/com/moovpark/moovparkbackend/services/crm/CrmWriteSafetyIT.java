package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGateway.ReceivedMail;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.CrmStageEventRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * Các luồng ghi không được đè lên nhau: webhook bounce lúc sales đổi giai đoạn, hai thư trả lời cùng lúc của một người
 * lạ, và so-sánh-rồi-ghi cho giai đoạn / người phụ trách.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmWriteSafetyIT {

    private static final String DOMAIN = "reply.moovpark.com";

    @Autowired CrmContactService contactService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmStageEventRepository stageEventRepository;
    @Autowired UserRepository userRepository;
    @Autowired PlatformTransactionManager transactionManager;

    @MockBean MailGateway mailGateway;
    @SpyBean InboundHtmlSanitizer sanitizer;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact newContact() {
        var d = contactService.create(new CreateContact("ghi-" + uid() + "@example.com", "TT " + uid(), "Lan", null,
                "Hà Nội", "VN", "test"));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    private User salesUser() {
        return userRepository.save(User.builder()
                .username("crm-ws-" + uid() + "@test.local").email("crm-ws-" + uid() + "@test.local")
                .password("{noop}x").fullName("sales").isActive(true).roles(Set.of(UserRole.SYSTEM_SALES)).build());
    }

    private CrmMessage sentOut(CrmContact c) {
        when(mailGateway.send(any())).thenReturn(new MailGateway.SendResult("re_out_" + uid()));
        var queued = messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chào", "Nội dung"), 1);
        outboxService.processOutbox();
        return messageRepository.findById(queued.messageId()).orElseThrow();
    }

    @Test
    @DisplayName("Webhook bounce chen vào giữa lúc sales lưu giai đoạn từ bản đọc cũ: cả bounced_at lẫn giai đoạn mới còn nguyên")
    void bounceSurvivesSaveFromStaleEntity() {
        CrmContact c = newContact();
        CrmMessage out = sentOut(c);
        String bounced = "{\"type\":\"email.bounced\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + out.getProviderId() + "\",\"bounce\":{\"type\":\"Permanent\"}}}";

        new TransactionTemplate(transactionManager).executeWithoutResult(s -> {
            CrmContact stale = contactRepository.findById(c.getId()).orElseThrow(); // bounced_at còn null trong bản này
            // Webhook chạy ở luồng khác (transaction riêng) và commit trước khi sales lưu.
            CompletableFuture.runAsync(() -> webhookService.handle("msg_" + uid(), bounced)).join();
            stale.setStage(CrmStage.DEMO);
            contactRepository.save(stale);
        });

        CrmContact after = contactRepository.findById(c.getId()).orElseThrow();
        assertEquals(CrmStage.DEMO, after.getStage());
        assertNotNull(after.getBouncedAt(), "bounced_at do webhook ghi không được bị bản đọc cũ ghi đè thành null");
        assertEquals(CrmMessageStatus.BOUNCED, messageRepository.findById(out.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Hai thư trả lời cùng lúc của một người lạ: một khách, hai thư, không thư nào bị nuốt thành 'trùng'")
    void parallelRepliesFromUnknownSenderKeepBothMessages() throws Exception {
        // Kéo dài transaction của lần ghi đầu (khoá UNIQUE giữ tới lúc commit) để lần thứ hai chắc chắn đụng vào.
        doAnswer(inv -> {
            Thread.sleep(400);
            return inv.callRealMethod();
        }).when(sanitizer).sanitize(any());

        String sender = "nguoi-la-" + uid() + "@khac.vn";
        String emailA = UUID.randomUUID().toString();
        String emailB = UUID.randomUUID().toString();
        when(mailGateway.fetchReceived(any())).thenReturn(new ReceivedMail("<p>Cho em xin báo giá</p>", null, null, Map.of()));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Future<CrmWebhookService.Outcome> a = pool.submit(() -> {
                go.await();
                return webhookService.handle("msg_" + uid(), received(emailA, sender));
            });
            Future<CrmWebhookService.Outcome> b = pool.submit(() -> {
                go.await();
                return webhookService.handle("msg_" + uid(), received(emailB, sender));
            });
            go.countDown();

            assertEquals(CrmWebhookService.Outcome.APPLIED, a.get());
            assertEquals(CrmWebhookService.Outcome.APPLIED, b.get());
        } finally {
            pool.shutdown();
        }

        CrmContact contact = contactRepository.findByEmail(sender).orElseThrow();
        List<CrmMessage> incoming = messageRepository.findByContactIdOrderByCreatedAtDesc(contact.getId()).stream()
                .filter(m -> m.getDirection() == CrmMessageDirection.IN).toList();
        assertEquals(2, incoming.size());
    }

    private static String received(String emailId, String from) {
        return "{\"type\":\"email.received\",\"created_at\":\"2026-10-28T05:00:00.000Z\",\"data\":{\"email_id\":\"" + emailId
                + "\",\"from\":\"" + from + "\",\"to\":[\"hello@" + DOMAIN + "\"],\"subject\":\"Hỏi giá\","
                + "\"message_id\":\"<in-" + uid() + "@mail.example>\"}}";
    }

    @Test
    @DisplayName("Đổi giai đoạn kèm expectedStage: đúng thì ghi và có sự kiện; sai (người khác vừa kéo thẻ) thì 409 CRM_CONFLICT và không đổi gì")
    void changeStageWithExpectedStage() {
        CrmContact c = newContact();
        User sales = salesUser();

        var moved = contactService.changeStage(c.getId(), new ChangeStage(CrmStage.CONTACTED, null, CrmStage.NEW), sales.getId());
        assertEquals(CrmStage.CONTACTED, moved.stage());
        long events = stageEventRepository.findAll().stream().filter(e -> e.getContactId().equals(c.getId())).count();
        assertEquals(1, events);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> contactService.changeStage(c.getId(), new ChangeStage(CrmStage.DEMO, null, CrmStage.NEW), sales.getId()));
        assertEquals("CRM_CONFLICT", ex.getErrorCode());
        assertEquals(CrmStage.CONTACTED, contactRepository.findById(c.getId()).orElseThrow().getStage());
        assertEquals(events, stageEventRepository.findAll().stream().filter(e -> e.getContactId().equals(c.getId())).count(),
                "xung đột không để lại sự kiện giai đoạn");
    }

    @Test
    @DisplayName("Gán người phụ trách kèm expectedOwnerUserId / expectUnassigned: sai thì 409, đúng thì ghi")
    void assignOwnerWithExpectation() {
        CrmContact c = newContact();
        User first = salesUser();
        User second = salesUser();

        assertThrows(ConflictException.class,
                () -> contactService.assignOwner(c.getId(), new AssignOwner(first.getId(), second.getId(), null)),
                "khách chưa có người phụ trách nên expectedOwner = second là sai");
        assertNull(contactRepository.findById(c.getId()).orElseThrow().getOwnerUserId());

        contactService.assignOwner(c.getId(), new AssignOwner(first.getId(), null, true));
        assertEquals(first.getId(), contactRepository.findById(c.getId()).orElseThrow().getOwnerUserId());

        assertThrows(ConflictException.class,
                () -> contactService.assignOwner(c.getId(), new AssignOwner(second.getId(), null, true)),
                "khách đã có người phụ trách nên expectUnassigned là sai");

        contactService.assignOwner(c.getId(), new AssignOwner(second.getId(), first.getId(), null));
        assertEquals(second.getId(), contactRepository.findById(c.getId()).orElseThrow().getOwnerUserId());
    }

    @Test
    @DisplayName("Mốc hoạt động chỉ đi tới: UPDATE có mục tiêu không kéo lùi last_activity_at")
    void touchActivityNeverMovesBackwards() {
        CrmContact c = newContact();
        LocalDateTime now = LocalDateTime.now().withNano(0);
        TransactionTemplate tx = new TransactionTemplate(transactionManager); // các UPDATE có mục tiêu chạy trong transaction của service

        tx.executeWithoutResult(s -> {
            contactRepository.touchActivity(c.getId(), now, now);
            assertEquals(0, contactRepository.touchActivity(c.getId(), now.minusDays(2), now), "mốc cũ hơn không được ghi");
        });

        assertEquals(now, contactRepository.findById(c.getId()).orElseThrow().getLastActivityAt());
        Integer forward = tx.execute(s -> contactRepository.touchActivity(c.getId(), now.plusMinutes(1), now));
        assertEquals(1, forward.intValue(), "mốc mới hơn thì ghi được");
    }
}
