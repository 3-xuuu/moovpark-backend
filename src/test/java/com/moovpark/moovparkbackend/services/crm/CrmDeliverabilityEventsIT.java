package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.CrmMessageClick;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageClickRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Sự kiện gửi thư của chiến dịch trên DB thật: loại bounce, lượt bấm link, huỷ đăng ký tính đúng chiến dịch, và điểm
 * khách sau khi bỏ điểm mở thư.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmDeliverabilityEventsIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmScoreService scoreService;
    @Autowired UnsubscribeTokenService tokens;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmMessageClickRepository clickRepository;
    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired PlatformTransactionManager transactionManager;

    @MockBean MailGateway mailGateway;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact contact(String group) {
        var d = contactService.create(new CreateContact("ev-" + uid() + "@example.com", "TT " + uid(), "Lan", null, "HN", "VN", "test"));
        contactService.setTags(d.id(), Set.of(group));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    /** Tạo chiến dịch cho nhóm {@code group} và gửi hết (gateway giả cấp providerId duy nhất). */
    private CampaignView sentCampaign(String group, int recipients) {
        Integer templateId = templateService.create(new SaveTemplate("Ev " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Xin chào {{contact_name}}"), 1).id();
        CampaignView view = campaignService.create(new CreateCampaign("Đợt " + uid(), templateId,
                new CampaignFilter(null, null, null, null, null, group, null), recipients), 1);
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
        outboxService.processOutbox();
        return view;
    }

    /** Lùi thư của một chiến dịch ra ngoài cửa sổ trần tần suất 7 ngày (test kịch bản gửi lại sau một tuần). */
    private void ageCampaign(CampaignView campaign) {
        jdbcTemplate.update("""
                UPDATE crm_messages SET sent_at = sent_at - INTERVAL '8 days',
                                        created_at = created_at - INTERVAL '8 days'
                WHERE campaign_id = ?
                """, campaign.id());
    }

    private CrmMessage messageOf(CampaignView campaign, CrmContact contact) {
        return messageRepository.findByCampaignId(campaign.id()).stream()
                .filter(m -> m.getContactId().equals(contact.getId())).findFirst().orElseThrow();
    }

    private void event(String type, String providerId, String extraData) {
        webhookService.handle("msg_" + uid(), "{\"type\":\"" + type + "\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + providerId + "\"" + extraData + "}}");
    }

    @Test
    @DisplayName("Bounce tạm thời lưu loại Transient và không chặn khách; vĩnh viễn lưu Permanent và chặn; suppressed lưu Suppressed")
    void bounceTypesAreStored() {
        String g = "g" + uid();
        CrmContact transientC = contact(g);
        CrmContact permanentC = contact(g);
        CrmContact suppressedC = contact(g);
        CampaignView campaign = sentCampaign(g, 3);

        event("email.bounced", messageOf(campaign, transientC).getProviderId(), ",\"bounce\":{\"type\":\"Transient\"}");
        event("email.bounced", messageOf(campaign, permanentC).getProviderId(), ",\"bounce\":{\"type\":\"Permanent\"}");
        event("email.suppressed", messageOf(campaign, suppressedC).getProviderId(), "");

        assertEquals("Transient", messageOf(campaign, transientC).getBounceType());
        assertNull(contactRepository.findById(transientC.getId()).orElseThrow().getBouncedAt());
        assertEquals("Permanent", messageOf(campaign, permanentC).getBounceType());
        assertNotNull(contactRepository.findById(permanentC.getId()).orElseThrow().getBouncedAt());
        assertEquals("Suppressed", messageOf(campaign, suppressedC).getBounceType());
        assertNotNull(contactRepository.findById(suppressedC.getId()).orElseThrow().getBouncedAt());
        assertEquals(CrmMessageStatus.BOUNCED, messageOf(campaign, transientC).getStatus());
    }

    @Test
    @DisplayName("Lượt bấm link: lưu URL đã bỏ query và fragment; bấm link huỷ đăng ký được ghi nhưng không tính là quan tâm (không cộng điểm)")
    void clicksAreStoredWithoutQueryAndUnsubscribeClicksDoNotScore() {
        String g = "g" + uid();
        CrmContact c = contact(g);
        CampaignView campaign = sentCampaign(g, 1);
        CrmMessage m = messageOf(campaign, c);

        event("email.clicked", m.getProviderId(), ",\"click\":{\"link\":\"https://moovpark.com/gia?utm_source=mail&email=lan@x.vn#top\"}");
        List<CrmMessageClick> clicks = clickRepository.findAll().stream().filter(k -> k.getMessageId().equals(m.getId())).toList();
        assertEquals(1, clicks.size());
        assertEquals("https://moovpark.com/gia", clicks.get(0).getUrl());
        assertFalse(clicks.get(0).isUnsubscribe());
        assertNotNull(messageRepository.findById(m.getId()).orElseThrow().getClickedAt());
        assertNotNull(messageRepository.findById(m.getId()).orElseThrow().getOpenedAt(), "bấm link suy ra đã mở (Phase T)");
        assertEquals(5, contactRepository.findById(c.getId()).orElseThrow().getScore());

        // Khách thứ hai chỉ bấm link huỷ. Nhóm riêng: trần 7 ngày của Phase 5 không cho gửi chiến dịch thứ hai
        // cho cùng một khách trong cùng một tuần.
        String otherGroup = "g" + uid();
        CrmContact other = contact(otherGroup);
        CampaignView second = sentCampaign(otherGroup, 1);
        CrmMessage om = messageOf(second, other);
        event("email.clicked", om.getProviderId(),
                ",\"click\":{\"link\":\"https://api.example.test/api/public/crm/unsubscribe?t=abc.def\"}");

        assertTrue(clickRepository.findAll().stream().anyMatch(k -> k.getMessageId().equals(om.getId()) && k.isUnsubscribe()));
        assertNull(messageRepository.findById(om.getId()).orElseThrow().getClickedAt(), "bấm huỷ không đặt clicked_at");
        assertNull(messageRepository.findById(om.getId()).orElseThrow().getOpenedAt(), "bấm huỷ không suy ra đã mở");
        assertEquals(0, contactRepository.findById(other.getId()).orElseThrow().getScore());
    }

    @Test
    @DisplayName("Bấm link suy ra đã mở; sự kiện mở thật đến muộn với mốc sớm hơn thì thắng, mốc muộn hơn không đè")
    void clickImpliesOpenAndTheEarliestOpenWins() {
        String g = "g" + uid();
        CrmContact c = contact(g);
        CampaignView campaign = sentCampaign(g, 1);
        CrmMessage m = messageOf(campaign, c);

        webhookService.handle("msg_" + uid(), "{\"type\":\"email.clicked\",\"created_at\":\"2026-10-28T05:10:00Z\",\"data\":{\"email_id\":\""
                + m.getProviderId() + "\",\"click\":{\"link\":\"https://moovpark.com/gia\"}}}");
        java.time.LocalDateTime inferred = messageRepository.findById(m.getId()).orElseThrow().getOpenedAt();
        assertNotNull(inferred, "bấm link suy ra đã mở");
        assertEquals(messageRepository.findById(m.getId()).orElseThrow().getClickedAt(), inferred);

        // Pixel mở thật đến muộn nhưng mốc sớm hơn lượt bấm: mốc thật thắng.
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.opened\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + m.getProviderId() + "\"}}");
        java.time.LocalDateTime real = messageRepository.findById(m.getId()).orElseThrow().getOpenedAt();
        assertTrue(real.isBefore(inferred), "mốc mở thật sớm hơn thắng");

        // Lượt mở sau đó (mốc muộn hơn) không đè lên mốc đã có.
        webhookService.handle("msg_" + uid(), "{\"type\":\"email.opened\",\"created_at\":\"2026-10-28T05:30:00Z\",\"data\":{\"email_id\":\""
                + m.getProviderId() + "\"}}");
        assertEquals(real, messageRepository.findById(m.getId()).orElseThrow().getOpenedAt());
    }

    @Test
    @DisplayName("Huỷ đăng ký bằng link v2 tính cho đúng chiến dịch; link v1 tính cho thư chiến dịch gần nhất; bấm lại không đổi gì")
    void unsubscribeIsAttributedToTheRightCampaign() {
        String g = "g" + uid();
        CrmContact c = contact(g);
        CampaignView first = sentCampaign(g, 1);
        // Chiến dịch thứ hai gửi sau cho cùng khách, nhưng phải lùi thư chiến dịch đầu ra ngoài cửa sổ 7 ngày của
        // trần tần suất Phase 5 — đây là kịch bản "tuần sau gửi tiếp", không phải hai chiến dịch liền nhau.
        ageCampaign(first);
        CampaignView second = sentCampaign(g, 1);

        contactService.unsubscribe(c.getId(), first.id());

        assertEquals(1, campaignService.get(first.id()).stats().unsubscribed());
        assertEquals(0, campaignService.get(second.id()).stats().unsubscribed(), "huỷ sau chiến dịch A không tính cho chiến dịch B");
        assertNotNull(contactRepository.findById(c.getId()).orElseThrow().getUnsubscribedAt());

        contactService.unsubscribe(c.getId(), second.id());
        assertEquals(1, campaignService.get(first.id()).stats().unsubscribed());

        // Khách khác huỷ bằng link cũ (v1, không mã chiến dịch): tính cho thư chiến dịch gần nhất của họ.
        CrmContact legacy = contact(g);
        CampaignView third = sentCampaign(g, 1);
        contactService.unsubscribe(legacy.getId(), null);
        assertEquals(1, campaignService.get(third.id()).stats().unsubscribed());
        contactService.unsubscribe(legacy.getId(), null);
        assertEquals(1, campaignService.get(third.id()).stats().unsubscribed(), "bấm lại không tính hai lần");
    }

    @Test
    @DisplayName("Điểm: lượt mở không có điểm; recomputeAll cho cùng kết quả với tính từng khách")
    void recomputeAllMatchesPerContactAndOpensScoreZero() {
        String g = "g" + uid();
        CrmContact c = contact(g);
        CrmContact quiet = contact(g);
        // Hai thư đã mở, một thư đã bấm, một thư trả lời thật, một form, một thư tự động.
        for (int i = 0; i < 2; i++) {
            messageRepository.save(CrmMessage.builder().contactId(c.getId()).direction(CrmMessageDirection.OUT)
                    .status(CrmMessageStatus.SENT).fromAddress("x").subject("o").openedAt(java.time.LocalDateTime.now())
                    .sentAt(java.time.LocalDateTime.now()).build());
        }
        messageRepository.save(CrmMessage.builder().contactId(c.getId()).direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.SENT).fromAddress("x").subject("c").clickedAt(java.time.LocalDateTime.now())
                .sentAt(java.time.LocalDateTime.now()).build());
        for (String sender : new String[]{CrmScoreService.INBOUND_SENDER, CrmScoreService.FORM_SENDER, CrmScoreService.AUTO_REPLY_SENDER}) {
            messageRepository.save(CrmMessage.builder().contactId(c.getId()).direction(CrmMessageDirection.IN)
                    .status(CrmMessageStatus.RECEIVED).fromAddress(sender).subject("i").sentAt(java.time.LocalDateTime.now()).build());
        }
        int expected = 5 + 10 + 20; // bấm + form + trả lời thật; mở và thư tự động không có điểm

        jdbcTemplate.update("UPDATE crm_contacts SET score = 99 WHERE id IN (?, ?)", c.getId(), quiet.getId());
        int changed = scoreService.recomputeAll();

        assertTrue(changed >= 2);
        assertEquals(expected, contactRepository.findById(c.getId()).orElseThrow().getScore());
        assertEquals(0, contactRepository.findById(quiet.getId()).orElseThrow().getScore());
        jdbcTemplate.update("UPDATE crm_contacts SET score = 99 WHERE id = ?", c.getId());
        // recompute chạy trong transaction của người gọi (webhook, thư đến, form), nên test cũng mở transaction.
        Integer perContact = new TransactionTemplate(transactionManager).execute(s -> scoreService.recompute(c.getId()));
        assertEquals(expected, perContact.intValue(), "tính từng khách phải ra cùng số với tính hàng loạt");
    }

    @Test
    @DisplayName("Thứ hạng trạng thái: sự kiện đến muộn không đè mất COMPLAINED (cầu dao đếm theo nó); FAILED không đè BOUNCED; bounce được đè FAILED")
    void laterEventsCannotEraseAWorseStatus() {
        String g = "g" + uid();
        CrmContact complainedC = contact(g);
        CrmContact bouncedC = contact(g);
        CrmContact failedC = contact(g);
        CampaignView campaign = sentCampaign(g, 3);

        String complainedId = messageOf(campaign, complainedC).getProviderId();
        event("email.complained", complainedId, "");
        event("email.bounced", complainedId, ",\"bounce\":{\"type\":\"Permanent\"}");
        event("email.failed", complainedId, "");
        assertEquals(CrmMessageStatus.COMPLAINED, messageOf(campaign, complainedC).getStatus(), "khiếu nại không bị bounce/failed đè");
        assertNull(messageOf(campaign, complainedC).getBounceType(), "thư vẫn là thư bị khiếu nại, không phải thư bounce");

        String bouncedId = messageOf(campaign, bouncedC).getProviderId();
        event("email.bounced", bouncedId, ",\"bounce\":{\"type\":\"Permanent\"}");
        event("email.failed", bouncedId, "");
        assertEquals(CrmMessageStatus.BOUNCED, messageOf(campaign, bouncedC).getStatus(), "FAILED không đè BOUNCED");
        event("email.complained", bouncedId, "");
        assertEquals(CrmMessageStatus.COMPLAINED, messageOf(campaign, bouncedC).getStatus(), "khiếu nại thì được đè bounce");

        String failedId = messageOf(campaign, failedC).getProviderId();
        event("email.failed", failedId, "");
        event("email.bounced", failedId, ",\"bounce\":{\"type\":\"Transient\"}");
        assertEquals(CrmMessageStatus.BOUNCED, messageOf(campaign, failedC).getStatus(), "bounce được đè FAILED");
    }
}
