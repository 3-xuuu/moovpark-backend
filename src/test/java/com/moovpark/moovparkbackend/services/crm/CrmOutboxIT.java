package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Outbox trên Postgres thật: lỗi lạ không làm thư kẹt, kiểm tra lại điều kiện ngay trước khi gửi, huỷ chiến dịch không
 * đè lên thư đang gửi, thư mồ côi sau khi tiến trình chết, và việc chuyển trạng thái chiến dịch do outbox làm chứ không
 * phải do lệnh GET. Mỗi test chỉ khẳng định trên thư của chính nó vì DB dùng chung giữa các test trong lớp.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmOutboxIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmMessageRepository messageRepository;

    @MockBean MailGateway mailGateway;

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact contact(String group) {
        var detail = contactService.create(new CreateContact("outbox-" + uid() + "@example.com", "TT " + uid(), "Lan",
                null, "Hà Nội", "VN", "test"));
        contactService.setTags(detail.id(), Set.of(group));
        return contactRepository.findById(detail.id()).orElseThrow();
    }

    private Integer queueOneToOne(CrmContact c) {
        return messageService.queueOneToOne(c.getId(), new SendMessage(null, "Chào", "Nội dung"), 1).messageId();
    }

    private CampaignView campaignOf(String group, int recipients) {
        Integer templateId = templateService.create(new SaveTemplate("Outbox " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Xin chào {{contact_name}}"), 1).id();
        return campaignService.create(new CreateCampaign("Đợt " + uid(), templateId,
                new CampaignFilter(null, null, null, null, null, group, null), recipients), 1);
    }

    private void sendOk() {
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
    }

    private CrmMessage reload(Integer id) {
        return messageRepository.findById(id).orElseThrow();
    }

    private void makeDue(Integer messageId) {
        CrmMessage m = reload(messageId);
        m.setNextAttemptAt(LocalDateTime.now().minusSeconds(1));
        messageRepository.save(m);
    }

    private static org.mockito.ArgumentMatcher<MailGateway.OutboundMail> forMessage(Integer id) {
        return mail -> ("crm-msg-" + id).equals(mail.idempotencyKey());
    }

    @Test
    @DisplayName("Lỗi lạ (không phải lỗi gateway) vẫn đi qua đường lỗi: thử lại tới hết lượt rồi FAILED/MAX_ATTEMPTS, không lộ PII")
    void unexpectedErrorsEndAsMaxAttempts() {
        when(mailGateway.send(any())).thenThrow(new IllegalStateException("boom lan@example.com"));
        Integer id = queueOneToOne(contact("g" + uid()));

        for (int i = 0; i < 10 && reload(id).getStatus() == CrmMessageStatus.QUEUED; i++) {
            outboxService.processOutbox();
            if (reload(id).getStatus() == CrmMessageStatus.QUEUED) makeDue(id);
        }

        CrmMessage m = reload(id);
        assertEquals(CrmMessageStatus.FAILED, m.getStatus());
        assertEquals("MAX_ATTEMPTS", m.getFailureCode());
        assertEquals(5, m.getAttempts());
        assertTrue(m.getLastError().contains("IllegalStateException"), m.getLastError());
        assertFalse(m.getLastError().contains("example.com"), "last_error không được chứa địa chỉ email");
        assertNull(m.getClaimedAt());
        assertNull(m.getNextAttemptAt());
    }

    @Test
    @DisplayName("Nhà cung cấp từ chối vĩnh viễn: FAILED ngay với mã PROVIDER_REJECTED")
    void permanentFailureHasProviderRejectedCode() {
        when(mailGateway.send(any())).thenThrow(new MailGatewayException("Resend HTTP 422", false));
        Integer id = queueOneToOne(contact("g" + uid()));

        outboxService.processOutbox();

        CrmMessage m = reload(id);
        assertEquals(CrmMessageStatus.FAILED, m.getStatus());
        assertEquals("PROVIDER_REJECTED", m.getFailureCode());
    }

    @Test
    @DisplayName("Thư 1-1 tới địa chỉ vừa bounce sau khi xếp hàng: không gọi gateway, FAILED/SUPPRESSED")
    void oneToOneToBouncedAddressIsNotSent() {
        sendOk();
        CrmContact c = contact("g" + uid());
        Integer id = queueOneToOne(c);
        c.setBouncedAt(LocalDateTime.now());
        contactRepository.save(c);

        outboxService.processOutbox();

        CrmMessage m = reload(id);
        assertEquals(CrmMessageStatus.FAILED, m.getStatus());
        assertEquals("SUPPRESSED", m.getFailureCode());
        verify(mailGateway, never()).send(argThat(forMessage(id)));
    }

    @Test
    @DisplayName("Huỷ chiến dịch để yên thư đang gửi; outbox thấy chiến dịch đã huỷ thì tự đóng thư đó mà không gọi gateway")
    void cancelLeavesInFlightMessageAndOutboxClosesIt() {
        sendOk();
        String g = "g" + uid();
        contact(g);
        contact(g);
        contact(g);
        CampaignView view = campaignOf(g, 3);
        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        CrmMessage inFlight = messages.get(0);
        // Giả lập thư vừa được outbox giành: còn trong hạn thuê 5 phút.
        inFlight.setClaimedAt(LocalDateTime.now());
        inFlight.setNextAttemptAt(LocalDateTime.now().plusMinutes(5));
        inFlight.setAttempts(1);
        messageRepository.save(inFlight);

        CampaignView cancelled = campaignService.cancel(view.id(), 1);

        assertEquals(CrmCampaignStatus.CANCELLED, cancelled.status());
        CrmCampaign campaign = campaignRepository.findById(view.id()).orElseThrow();
        assertNotNull(campaign.getCancelledAt());
        assertEquals(1, campaign.getCancelledByUserId());
        assertEquals(CrmMessageStatus.QUEUED, reload(inFlight.getId()).getStatus(), "thư đang gửi không bị lệnh huỷ đụng tới");
        for (CrmMessage other : messages.subList(1, 3)) {
            CrmMessage after = reload(other.getId());
            assertEquals(CrmMessageStatus.FAILED, after.getStatus());
            assertEquals("CAMPAIGN_CANCELLED", after.getFailureCode());
        }

        makeDue(inFlight.getId());
        outboxService.processOutbox();

        CrmMessage closed = reload(inFlight.getId());
        assertEquals(CrmMessageStatus.FAILED, closed.getStatus());
        assertEquals("CAMPAIGN_CANCELLED", closed.getFailureCode());
        verify(mailGateway, never()).send(argThat(forMessage(inFlight.getId())));
        assertEquals(CrmCampaignStatus.CANCELLED, campaignService.get(view.id()).status(), "huỷ không bị outbox ghi đè thành DONE");
    }

    @Test
    @DisplayName("Chiến dịch đi QUEUED → SENDING → DONE do outbox làm; lệnh GET không tự ghi trạng thái")
    void campaignStatusIsMovedByOutboxNotByGet() {
        String g = "g" + uid();
        contact(g);
        contact(g);
        CampaignView view = campaignOf(g, 2);
        AtomicReference<CrmCampaignStatus> statusWhileSending = new AtomicReference<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            statusWhileSending.compareAndSet(null, campaignRepository.findById(view.id()).orElseThrow().getStatus());
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });

        // Mọi thư đã SENT nhưng chưa có outbox nào chạy: GET chỉ đọc nên trạng thái phải còn nguyên.
        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        for (CrmMessage m : messages) {
            m.setStatus(CrmMessageStatus.SENT);
            m.setSentAt(LocalDateTime.now());
            messageRepository.save(m);
        }
        assertEquals(CrmCampaignStatus.QUEUED, campaignService.get(view.id()).status());
        assertEquals(CrmCampaignStatus.QUEUED, campaignRepository.findById(view.id()).orElseThrow().getStatus());
        outboxService.processOutbox();
        CrmCampaign done = campaignRepository.findById(view.id()).orElseThrow();
        assertEquals(CrmCampaignStatus.DONE, done.getStatus());
        assertNotNull(done.getCompletedAt());

        // Chiến dịch thứ hai gửi thật: gateway thấy trạng thái SENDING giữa chừng, cuối cùng DONE.
        String g2 = "g" + uid();
        contact(g2);
        CampaignView second = campaignOf(g2, 1);
        // doAnswer thay vì when(...): when(mock.send(any())) gọi chính mock ngay lúc khai báo và sẽ chạy nhầm câu trả
        // lời cũ, làm statusWhileSending dính trạng thái của chiến dịch đầu.
        statusWhileSending.set(null);
        doAnswer(inv -> {
            statusWhileSending.compareAndSet(null, campaignRepository.findById(second.id()).orElseThrow().getStatus());
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        }).when(mailGateway).send(any());
        outboxService.processOutbox();

        assertEquals(CrmCampaignStatus.SENDING, statusWhileSending.get());
        CrmCampaign finished = campaignRepository.findById(second.id()).orElseThrow();
        assertEquals(CrmCampaignStatus.DONE, finished.getStatus());
        assertNotNull(finished.getStartedAt());
        assertNotNull(finished.getCompletedAt());
    }

    @Test
    @DisplayName("Thư mồ côi (tiến trình chết giữa chừng): còn lượt thì gửi lại, hết lượt thì FAILED/MAX_ATTEMPTS")
    void orphanedLeaseIsRetriedOrFailed() {
        sendOk();
        Integer retry = queueOneToOne(contact("g" + uid()));
        Integer exhausted = queueOneToOne(contact("g" + uid()));
        for (Integer id : List.of(retry, exhausted)) {
            CrmMessage m = reload(id);
            m.setClaimedAt(LocalDateTime.now().minusMinutes(10));
            m.setNextAttemptAt(LocalDateTime.now().minusMinutes(5));
            m.setAttempts(id.equals(retry) ? 1 : 5);
            messageRepository.save(m);
        }

        outboxService.processOutbox();

        assertEquals(CrmMessageStatus.SENT, reload(retry).getStatus());
        CrmMessage dead = reload(exhausted);
        assertEquals(CrmMessageStatus.FAILED, dead.getStatus());
        assertEquals("MAX_ATTEMPTS", dead.getFailureCode());
        assertNull(dead.getClaimedAt());
        verify(mailGateway, never()).send(argThat(forMessage(exhausted)));
    }

    @Test
    @DisplayName("Resend lỗi tạm: luồng ưu tiên dừng sau thư đầu, không thử hết lô (các thư còn lại để tick sau)")
    void priorityLaneStopsWhenProviderIsTroubled() {
        when(mailGateway.send(any())).thenThrow(new MailGatewayException("Resend HTTP 503", true));
        Integer a = queueOneToOne(contact("g" + uid()));
        Integer b = queueOneToOne(contact("g" + uid()));
        Integer c = queueOneToOne(contact("g" + uid()));

        outboxService.processOutbox();

        long attempted = List.of(a, b, c).stream().filter(id -> reload(id).getAttempts() > 0).count();
        assertEquals(1, attempted, "chỉ thư đầu bị thử; thư sau không tốn thêm lượt thử trong một sự cố nhà cung cấp");
        for (Integer id : List.of(a, b, c)) assertEquals(CrmMessageStatus.QUEUED, reload(id).getStatus());
    }

    @Test
    @DisplayName("Lỗi riêng của MỘT thư chiến dịch (không phải lỗi nhà cung cấp) không dừng luồng: các thư lành phía sau vẫn đi")
    void poisonedCampaignMessageDoesNotStopTheLane() {
        String g = "g" + uid();
        contact(g);
        contact(g);
        contact(g);
        CampaignView view = campaignOf(g, 3);
        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        // Thư có id nhỏ nhất đi trước: làm nó hỏng bằng một lỗi không phải MailGatewayException.
        CrmMessage poisoned = messages.stream().min(java.util.Comparator.comparing(CrmMessage::getId)).orElseThrow();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            MailGateway.OutboundMail mail = inv.getArgument(0);
            if (("crm-msg-" + poisoned.getId()).equals(mail.idempotencyKey())) throw new IllegalStateException("hỏng riêng thư này");
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });

        int sent = outboxService.processOutbox();

        assertEquals(2, messages.stream().filter(m -> !m.getId().equals(poisoned.getId()))
                .filter(m -> reload(m.getId()).getStatus() == CrmMessageStatus.SENT).count(), "hai thư lành vẫn đi");
        assertTrue(sent >= 2);
        CrmMessage after = reload(poisoned.getId());
        assertEquals(CrmMessageStatus.QUEUED, after.getStatus(), "thư hỏng chờ thử lại, không FAILED ngay");
        assertEquals(1, after.getAttempts());
        assertNotNull(after.getNextAttemptAt());
    }
}
