package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Chiến dịch hàng loạt trên Postgres thật: người nhận đủ điều kiện, chặn tạo từ bản xem trước cũ, chân thư và header
 * huỷ đăng ký, kiểm tra lại lúc gửi, huỷ chiến dịch, số liệu và chấm điểm.
 */
@SpringBootTest
@ActiveProfiles("test")
class CrmCampaignIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired UserRepository userRepository;
    @Autowired UnsubscribeTokenService unsubscribeTokens;
    @Autowired EntityManager entityManager;

    @MockBean MailGateway mailGateway;

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User admin() {
        return userRepository.save(User.builder().username("camp-" + uid() + "@test.local").email("camp-" + uid() + "@test.local")
                .password("{noop}x").fullName("mkt").isActive(true).roles(Set.of(UserRole.SYSTEM_MARKETING)).build());
    }

    /**
     * Khách với tag nhóm riêng của test để bộ lọc chỉ chọn đúng nhóm này, không lẫn dữ liệu test khác. Truyền
     * {@link CrmInquiryService#NO_NEWSLETTER_TAG} để tạo khách chưa đồng ý nhận bản tin: tag đó do hệ thống giữ theo
     * trạng thái đồng ý nên phải đặt qua {@code changeConsent}, không qua {@code setTags}.
     */
    private CrmContact contact(String group, String... extraTags) {
        var detail = contactService.create(new CreateContact("camp-" + uid() + "@example.com", "TT " + uid(), "Lan",
                null, "Hà Nội", "VN", "test"));
        Set<String> tags = new java.util.HashSet<>(Set.of(group));
        boolean noConsent = false;
        for (String t : extraTags) {
            if (CrmInquiryService.NO_NEWSLETTER_TAG.equals(t)) noConsent = true;
            else tags.add(t);
        }
        contactService.setTags(detail.id(), tags);
        if (noConsent) {
            contactService.changeConsent(detail.id(), new com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent(
                    com.moovpark.moovparkbackend.models.enums.CrmConsent.NOT_GIVEN, null), 1, true);
        }
        return contactRepository.findById(detail.id()).orElseThrow();
    }

    private Integer campaignTemplate(String subject) {
        return templateService.create(new SaveTemplate("Camp " + uid(), CrmTemplateKind.CAMPAIGN, subject,
                "Xin chào {{contact_name}}"), 1).id();
    }

    private CampaignFilter group(String tag) {
        return new CampaignFilter(null, null, null, null, null, tag, null);
    }

    /** Ghi lại mọi thư gửi đi của gateway giả để đối chiếu header. */
    private List<MailGateway.OutboundMail> capture() {
        List<MailGateway.OutboundMail> sent = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            sent.add(inv.getArgument(0));
            return new MailGateway.SendResult("re_" + UUID.randomUUID());
        });
        return sent;
    }

    @Test
    @DisplayName("Xem trước: loại khách huỷ đăng ký, bounce và chưa đồng ý nhận bản tin, đếm đúng từng nhóm")
    void previewExcludesBlockedAndNoConsent() {
        String g = "g" + uid();
        contact(g);
        CrmContact unsub = contact(g);
        CrmContact bounced = contact(g);
        contact(g, CrmInquiryService.NO_NEWSLETTER_TAG);
        contactService.unsubscribe(unsub.getId());
        bounced.setBouncedAt(LocalDateTime.now());
        contactRepository.save(bounced);

        var preview = campaignService.preview(new PreviewCampaign(campaignTemplate("Chào"), group(g)));

        assertEquals(4, preview.matching());
        assertEquals(1, preview.eligible());
        assertEquals(2, preview.blocked());
        assertEquals(1, preview.noConsent());
        assertEquals(1, preview.sample().size());
        assertTrue(preview.sample().get(0).emailMasked().contains("***@"), "email người nhận mẫu phải được che");
    }

    @Test
    @DisplayName("Template 1-1 hoặc đã lưu trữ không dùng được cho chiến dịch")
    void rejectsWrongTemplates() {
        String g = "g" + uid();
        contact(g);
        Integer oneToOne = templateService.create(new SaveTemplate("OneToOne " + uid(), CrmTemplateKind.ONE_TO_ONE, "s", "b"), 1).id();
        Integer archived = campaignTemplate("Cũ");
        templateService.archive(archived);

        assertThrows(BusinessException.class, () -> campaignService.preview(new PreviewCampaign(oneToOne, group(g))));
        assertThrows(BusinessException.class, () -> campaignService.preview(new PreviewCampaign(archived, group(g))));
    }

    @Test
    @DisplayName("Tạo chiến dịch: mỗi khách đủ điều kiện một thư QUEUED có link huỷ; đếm lệch thì từ chối; không ai nhận thì từ chối")
    void createQueuesOneMessagePerEligibleContact() {
        String g = "g" + uid();
        CrmContact a = contact(g);
        CrmContact b = contact(g);
        contact(g, CrmInquiryService.NO_NEWSLETTER_TAG);
        Integer templateId = campaignTemplate("Ưu đãi " + uid());

        assertThrows(BusinessException.class,
                () -> campaignService.create(new CreateCampaign("C", templateId, group(g), 3), 1), "bản xem trước cũ");
        assertThrows(BusinessException.class,
                () -> campaignService.create(new CreateCampaign("C", templateId, group("khong-co-" + uid()), 0), 1), "không có người nhận");

        CampaignView view = campaignService.create(new CreateCampaign("Đợt 1", templateId, group(g), 2), admin().getId());

        assertEquals(CrmCampaignStatus.QUEUED, view.status());
        assertEquals(2, view.stats().total());
        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        assertEquals(Set.of(a.getId(), b.getId()), messages.stream().map(CrmMessage::getContactId).collect(java.util.stream.Collectors.toSet()));
        for (CrmMessage m : messages) {
            assertEquals(CrmMessageStatus.QUEUED, m.getStatus());
            assertTrue(m.getFromAddress().contains("news.moovpark.com"), m.getFromAddress());
            var verified = unsubscribeTokens.verify(m.getHtml().replaceAll("(?s).*unsubscribe\\?t=([^\"&]+).*", "$1"));
            assertTrue(verified.isPresent() && verified.getAsInt() == m.getContactId(), "link huỷ đăng ký ký đúng cho khách này");
        }
    }

    @Test
    @DisplayName("Gửi chiến dịch: có header List-Unsubscribe một chạm; khách huỷ đăng ký sau khi xếp hàng không bị gửi")
    void sendAddsHeadersAndRechecksUnsubscribe() {
        String g = "g" + uid();
        String subject = "Gui-" + uid();
        CrmContact stays = contact(g);
        CrmContact leaves = contact(g);
        Integer templateId = campaignTemplate(subject);
        CampaignView view = campaignService.create(new CreateCampaign("Đợt gửi", templateId, group(g), 2), admin().getId());
        var sent = capture();

        contactService.unsubscribe(leaves.getId());
        outboxService.processOutbox();

        var mine = sent.stream().filter(m -> subject.equals(m.subject())).toList();
        assertEquals(1, mine.size(), "chỉ khách còn đăng ký được gửi");
        assertTrue(mine.get(0).headers().get("List-Unsubscribe").startsWith("<https://api.example.test/api/public/crm/unsubscribe?t="));
        assertEquals("List-Unsubscribe=One-Click", mine.get(0).headers().get("List-Unsubscribe-Post"));

        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        CrmMessage skipped = messages.stream().filter(m -> m.getContactId().equals(leaves.getId())).findFirst().orElseThrow();
        assertEquals(CrmMessageStatus.FAILED, skipped.getStatus());
        assertNotNull(skipped.getLastError());
        CrmMessage delivered = messages.stream().filter(m -> m.getContactId().equals(stays.getId())).findFirst().orElseThrow();
        assertEquals(CrmMessageStatus.SENT, delivered.getStatus());

        var after = campaignService.get(view.id());
        assertEquals(CrmCampaignStatus.DONE, after.status(), "không còn thư chờ gửi");
        assertEquals(1, after.stats().sent());
        assertEquals(1, after.stats().failed());
        assertEquals(1, after.stats().unsubscribed());
    }

    @Test
    @DisplayName("Huỷ chiến dịch: thư chưa gửi bị huỷ, thư đã gửi giữ nguyên; huỷ lại không đổi gì")
    void cancelFailsOnlyQueuedMessages() {
        String g = "g" + uid();
        contact(g);
        contact(g);
        Integer templateId = campaignTemplate("Huy-" + uid());
        CampaignView view = campaignService.create(new CreateCampaign("Đợt huỷ", templateId, group(g), 2), 1);
        List<CrmMessage> messages = messageRepository.findByCampaignId(view.id());
        CrmMessage alreadySent = messages.get(0);
        alreadySent.setStatus(CrmMessageStatus.SENT);
        messageRepository.save(alreadySent);

        CampaignView cancelled = campaignService.cancel(view.id(), 1);
        CampaignView again = campaignService.cancel(view.id(), 1);

        assertEquals(CrmCampaignStatus.CANCELLED, cancelled.status());
        assertEquals(CrmCampaignStatus.CANCELLED, again.status());
        assertEquals(0, again.stats().queued());
        assertEquals(1, again.stats().failed());
        assertEquals(1, again.stats().sent());
    }

    @Test
    @Transactional
    @DisplayName("Danh sách chiến dịch gom thống kê trong số câu SQL cố định")
    void listAggregatesStatisticsInBoundedQueries() {
        String firstGroup = "g" + uid();
        String secondGroup = "g" + uid();
        contact(firstGroup);
        contact(secondGroup);
        Integer templateId = campaignTemplate("Tong-hop-" + uid());
        CampaignView first = campaignService.create(new CreateCampaign("Đợt A", templateId, group(firstGroup), 1), 1);
        CampaignView second = campaignService.create(new CreateCampaign("Đợt B", templateId, group(secondGroup), 1), 1);
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        List<CampaignView> campaigns = campaignService.list();

        assertTrue(campaigns.stream().anyMatch(c -> c.id().equals(first.id()) && c.stats().total() == 1));
        assertTrue(campaigns.stream().anyMatch(c -> c.id().equals(second.id()) && c.stats().total() == 1));
        assertTrue(statistics.getPrepareStatementCount() <= 3,
                "danh sách và thống kê phải dùng số câu SQL cố định, thực tế=" + statistics.getPrepareStatementCount());
    }

    @Test
    @Transactional
    @DisplayName("Danh sách chiến dịch chỉ nạp 50 dòng mới nhất từ database")
    void listLimitsCampaignRowsAtDatabase() {
        Integer templateId = campaignTemplate("Gioi-han-" + uid());
        List<CrmCampaign> seeded = java.util.stream.IntStream.range(0, 55)
                .mapToObj(i -> CrmCampaign.builder().name("Đợt " + i).templateId(templateId).filters("{}")
                        .status(CrmCampaignStatus.DONE).createdByUserId(1).queuedAt(LocalDateTime.now()).build())
                .toList();
        campaignRepository.saveAll(seeded);
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        List<CampaignView> campaigns = campaignService.list();

        assertEquals(50, campaigns.size());
        assertTrue(statistics.getEntityLoadCount() <= 50,
                "không được nạp toàn bộ lịch sử rồi mới cắt, số entity=" + statistics.getEntityLoadCount());
    }

    @Test
    @DisplayName("Điểm: mở thư không có điểm (Apple Mail tự mở), bấm link +5; webhook lặp không cộng thêm")
    void scoreIsRecomputedFromSignals() {
        String g = "g" + uid();
        CrmContact c = contact(g);
        Integer templateId = campaignTemplate("Diem-" + uid());
        CampaignView view = campaignService.create(new CreateCampaign("Đợt điểm", templateId, group(g), 1), 1);
        capture();
        outboxService.processOutbox();
        CrmMessage m = messageRepository.findByCampaignId(view.id()).get(0);
        String providerId = m.getProviderId();
        assertNotNull(providerId);

        String svixOpen = "msg_" + uid();
        webhookService.handle(svixOpen, "{\"type\":\"email.opened\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\"" + providerId + "\"}}");
        webhookService.handle(svixOpen, "{\"type\":\"email.opened\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\"" + providerId + "\"}}");
        assertEquals(0, contactRepository.findById(c.getId()).orElseThrow().getScore(), "lượt mở không có điểm");

        webhookService.handle("msg_" + uid(), "{\"type\":\"email.clicked\",\"created_at\":\"2026-10-28T05:01:00Z\",\"data\":{\"email_id\":\"" + providerId + "\"}}");
        assertEquals(5, contactRepository.findById(c.getId()).orElseThrow().getScore(), "+5 bấm");
    }

    @Test
    @DisplayName("Token huỷ đăng ký: ký đúng chạy được, sửa một ký tự hay rỗng thì không")
    void tokenRoundTrip() {
        String token = unsubscribeTokens.sign(42);

        assertEquals(42, unsubscribeTokens.verify(token).getAsInt());
        assertTrue(unsubscribeTokens.verify(token.substring(0, token.length() - 1) + (token.endsWith("A") ? "B" : "A")).isEmpty());
        assertTrue(unsubscribeTokens.verify("43" + token.substring(token.indexOf('.'))).isEmpty());
        assertTrue(unsubscribeTokens.verify("").isEmpty());
        assertTrue(unsubscribeTokens.verify(null).isEmpty());
        assertTrue(unsubscribeTokens.verify("khong.hop-le").isEmpty());
    }
}
