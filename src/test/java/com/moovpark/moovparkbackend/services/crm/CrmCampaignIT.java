package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveCampaignDraft;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ScheduleCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.TestCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.UpdateCampaignDraft;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SavedFilter;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignExclusionReason;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Chiến dịch hàng loạt trên Postgres thật: người nhận đủ điều kiện, chặn tạo từ bản xem trước cũ, chân thư và header
 * huỷ đăng ký, kiểm tra lại lúc gửi, huỷ chiến dịch, số liệu và chấm điểm.
 */
@SpringBootTest(properties = {
        "app.crm.markets.DE.zone=Europe/Berlin",
        "app.crm.markets.DE.locale=de"
})
@ActiveProfiles("test")
class CrmCampaignIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmSavedViewService savedViewService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmCampaignDraftService draftService;
    @Autowired CrmMessageService messageService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired UserRepository userRepository;
    @Autowired UnsubscribeTokenService unsubscribeTokens;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @MockBean MailGateway mailGateway;

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private User marketing() {
        return userRepository.save(User.builder().username("camp-" + uid() + "@test.local").email("camp-" + uid() + "@test.local")
                .password("{noop}x").fullName("mkt").isActive(true).roles(Set.of(UserRole.SYSTEM_MARKETING)).build());
    }

    private User sysAdmin() {
        return userRepository.save(User.builder().username("camp-admin-" + uid() + "@test.local")
                .email("camp-admin-" + uid() + "@test.local").password("{noop}x").fullName("admin").isActive(true)
                .roles(Set.of(UserRole.SYSTEM_ADMIN)).build());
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

    /**
     * Seed nhanh khách cho test chiến dịch v2: đặt thẳng trạng thái để kiểm từng lý do loại mà không phụ thuộc
     * logic tạo khách (nhất là nước GDPR, nơi tạo khách không bao giờ tự GRANTED).
     */
    private CrmContact seedContact(String group, String country, String contactName, CrmConsent consent,
                                   boolean documented, LocalDateTime unsubscribedAt) {
        return seedContact(group, country, contactName, consent, documented, unsubscribedAt, null);
    }

    private CrmContact seedContact(String group, String country, String contactName, CrmConsent consent,
                                   boolean documented, LocalDateTime unsubscribedAt, Integer ownerUserId) {
        var builder = CrmContact.builder()
                .email("seed-" + uid() + "@example.com")
                .centerName("TT " + uid())
                .contactName(contactName)
                .province("Hà Nội")
                .country(country)
                .source(CrmSource.MANUAL)
                .marketingConsent(consent)
                .ownerUserId(ownerUserId)
                .tags(new java.util.HashSet<>(Set.of(group)));
        if (documented) {
            builder.consentBasis("Khách đồng ý qua email ngày 1/1");
            builder.consentAt(LocalDateTime.now().minusDays(1));
        }
        if (unsubscribedAt != null) builder.unsubscribedAt(unsubscribedAt);
        return contactRepository.save(builder.build());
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

        CampaignView view = campaignService.create(new CreateCampaign("Đợt 1", templateId, group(g), 2), marketing().getId());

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
        CampaignView view = campaignService.create(new CreateCampaign("Đợt gửi", templateId, group(g), 2), marketing().getId());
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

    // ───────────────────────── Phase 5: chiến dịch v2 ─────────────────────────

    @Test
    @DisplayName("Nháp: tạo, sửa, xoá; nháp không tạo thư; danh sách có page và shim cũ vẫn trả mảng")
    void draftCrudKeepsLegacyShape() {
        String g = "g" + uid();
        CrmContact seed = contact(g);
        Integer templateId = campaignTemplate("Nhap-" + uid());
        User mkt = marketing();

        CampaignView created = draftService.createDraft(new SaveCampaignDraft("Nháp A", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());

        assertEquals(CrmCampaignStatus.DRAFT, created.status());
        assertNull(created.scheduledAt());
        assertEquals("VN", created.country());
        assertEquals(1, created.expectedCount());
        assertEquals(0, messageRepository.findByCampaignId(created.id()).size(), "nháp không được tạo thư");
        var mail = draftService.emailPreview(created.id(), seed.getId());
        assertNotNull(mail.subject());
        assertTrue(mail.html().contains("Xin chào"), "email preview dựng đúng thân thư của mẫu");
        CrmCampaign stored = campaignRepository.findById(created.id()).orElseThrow();
        assertEquals("Xin chào {{contact_name}}", stored.getBodyMarkdownSnapshot());
        assertNotNull(stored.getSubjectSnapshot());

        CampaignView updated = draftService.updateDraft(created.id(), new UpdateCampaignDraft("Nháp B", templateId,
                group(g), null, "VN", 1), mkt.getId());
        assertEquals("Nháp B", updated.name());
        assertTrue(campaignService.page(0, 10).items().stream().anyMatch(c -> c.id().equals(created.id())),
                "có page thì trả dạng trang và chứa chiến dịch vừa tạo");
        assertTrue(campaignService.list().stream().anyMatch(c -> c.id().equals(created.id())),
                "không page thì vẫn trả mảng cho web cũ");

        draftService.deleteDraft(created.id(), mkt.getId());
        assertFalse(campaignRepository.existsById(created.id()));

        CampaignView legacy = campaignService.create(new CreateCampaign("Cũ", templateId, group(g), 1), mkt.getId());
        assertEquals(CrmCampaignStatus.QUEUED, legacy.status(), "POST /campaigns cũ vẫn tạo và xếp hàng ngay");
        assertThrows(ConflictException.class, () -> draftService.deleteDraft(legacy.id(), mkt.getId()),
                "chỉ DRAFT mới xoá được");
    }

    @Test
    @DisplayName("Audience preview: đếm theo lý do loại, biến thiếu, thị trường và trần tần suất")
    void audiencePreviewCountsEveryExclusionReason() {
        String g = "g" + uid();
        Integer templateId = campaignTemplate("Chao-" + uid());
        seedContact(g, "DE", "Lan", CrmConsent.GRANTED, true, null);
        seedContact(g, "DE", "Lan", CrmConsent.GRANTED, true, LocalDateTime.now());
        seedContact(g, "DE", "Lan", CrmConsent.NOT_GIVEN, false, null);
        seedContact(g, "SG", "Lan", CrmConsent.GRANTED, true, null);
        seedContact(g, "DE", "Lan", CrmConsent.GRANTED, false, null);
        seedContact(g, "DE", null, CrmConsent.GRANTED, true, null);
        CrmContact frequent = seedContact(g, "DE", "Lan", CrmConsent.GRANTED, true, null);

        CrmCampaign recent = campaignRepository.save(CrmCampaign.builder().name("Gần đây " + uid())
                .templateId(templateId).filters("{}").status(CrmCampaignStatus.DONE).createdByUserId(1).build());
        messageRepository.save(CrmMessage.builder().contactId(frequent.getId()).campaignId(recent.getId())
                .templateId(templateId).direction(com.moovpark.moovparkbackend.models.enums.CrmMessageDirection.OUT)
                .status(CrmMessageStatus.SENT).fromAddress("news@test.local").subject("cũ")
                .sentAt(LocalDateTime.now()).recipientDomain("example.com").build());

        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("DE", templateId, group(g), null,
                "DE", 1, "draft-" + uid()), 1);
        var preview = draftService.audiencePreview(draft.id());

        assertEquals(7, preview.matching());
        assertEquals(1, preview.eligible());
        assertEquals(1, preview.outOfMarket());
        assertEquals(1, preview.blocked());
        assertEquals(2, preview.noConsent());
        assertEquals(1, preview.frequencyCapped());
        assertEquals(1, preview.missingVariables());
        assertEquals(1, preview.sample().size());
        assertEquals(1, preview.missingByVariable().get("contact_name"));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.OUT_OF_MARKET.name()));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.UNSUBSCRIBED.name()));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.NO_CONSENT.name()));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.GDPR_NO_BASIS.name()));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.FREQUENCY_CAP.name()));
        assertEquals(1, preview.excludedByReason().get(CrmCampaignExclusionReason.MISSING_VARIABLES.name()));
        assertFalse(preview.stale());
    }

    @Test
    @DisplayName("Gửi thử: tới chính người bấm, có [TEST], audit TEST_SEND, không tạo thư trong chiến dịch")
    void testSendDoesNotCreateCampaignMessages() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Thu-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Thử", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        var sent = capture();
        long before = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());

        var result = draftService.sendTest(draft.id(), new TestCampaign(null), mkt.getId(), "mkt-" + uid() + "@test.local");

        assertEquals(1, sent.size());
        assertTrue(sent.get(0).subject().startsWith("[TEST] "), "thư thử phải có tiền tố [TEST]");
        assertTrue(sent.get(0).to().startsWith("mkt-"), "gửi tới email của người bấm");
        assertTrue(messageRepository.findByCampaignId(draft.id()).isEmpty(), "thư thử không vào chiến dịch");
        assertFalse(result.realMail(), "provider log thì phải nói chưa gửi thật");
        long after = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
        assertEquals(before + 1, after, "mỗi lần gửi thử ghi một dòng TEST_SEND");
    }

    @Test
    @DisplayName("Hẹn giờ: giữ DRAFT tới hạn, job đổi QUEUED và tạo thư; đặt lịch hai lần cùng mã không nhân đôi")
    void scheduleQueuesOnlyWhenDue() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Hen-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Hẹn", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        LocalDateTime marketTime = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(10);
        String scheduleId = "sched-" + uid();

        CampaignView scheduled = draftService.schedule(draft.id(), new ScheduleCampaign(marketTime, 1, scheduleId), mkt.getId());
        assertEquals(CrmCampaignStatus.DRAFT, scheduled.status(), "hẹn giờ chưa đổi trạng thái");
        assertNotNull(scheduled.scheduledAt());
        assertTrue(messageRepository.findByCampaignId(draft.id()).isEmpty(), "chưa tới hạn thì chưa tạo thư");

        CampaignView again = draftService.schedule(draft.id(), new ScheduleCampaign(marketTime, 1, scheduleId), mkt.getId());
        assertEquals(scheduled.scheduledAt().withNano(0), again.scheduledAt().withNano(0),
                "cùng scheduleRequestId là idempotent");

        int queued = draftService.queueDueScheduled(LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertTrue(queued >= 1);
        assertEquals(CrmCampaignStatus.QUEUED, campaignService.get(draft.id()).status());
        assertEquals(1, messageRepository.findByCampaignId(draft.id()).size());
    }

    @Test
    @DisplayName("Batch: 500 người nhận tạo 500 thư trong một lần xếp hàng")
    void queuesFiveHundredRecipientsInBatches() {
        String g = "g" + uid();
        List<CrmContact> contacts = java.util.stream.IntStream.range(0, 500)
                .mapToObj(i -> CrmContact.builder()
                        .email("batch-" + uid() + "-" + i + "@example.com")
                        .centerName("TT batch " + i)
                        .contactName("Lan " + i)
                        .province("Hà Nội")
                        .country("VN")
                        .source(CrmSource.MANUAL)
                        .marketingConsent(CrmConsent.GRANTED)
                        .consentBasis("Khách đồng ý qua email")
                        .consentAt(LocalDateTime.now().minusDays(1))
                        .tags(new java.util.HashSet<>(Set.of(g)))
                        .build())
                .toList();
        contactRepository.saveAll(contacts);
        Integer templateId = campaignTemplate("Batch-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("500", templateId, group(g), null,
                "VN", 500, "draft-" + uid()), mkt.getId());

        draftService.sendDraft(draft.id(), mkt.getId());

        assertEquals(CrmCampaignStatus.QUEUED, campaignService.get(draft.id()).status());
        assertEquals(500, messageRepository.findByCampaignId(draft.id()).size());
    }

    @Test
    @DisplayName("Phạm vi: audience của người tạo không mở rộng sang khách ngoài vùng của người tạo")
    void audienceUsesCreatorScope() {
        String g = "g" + uid();
        contact(g); // VN
        seedContact(g, "SG", "Lan", CrmConsent.GRANTED, true, null);
        Integer templateId = campaignTemplate("Scope-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Vùng", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());

        var global = draftService.audiencePreview(draft.id());
        assertEquals(2, global.matching());
        assertEquals(1, global.outOfMarket());

        var scoped = draftService.audiencePreview(draft.id(), new CrmScope(CrmScope.Level.COUNTRIES, Set.of("VN"),
                mkt.getId(), List.of(), Set.of(), false));
        assertEquals(1, scoped.matching(), "khách SG nằm ngoài phạm vi người tạo");
        assertEquals(0, scoped.outOfMarket(), "ngoài phạm vi thì không còn là ứng viên để đếm out-of-market");
        assertEquals(1, scoped.eligible());
    }

    @Test
    @DisplayName("Hẹn giờ chốt nội dung: sửa mẫu sau đó (preheader/CTA/locale) không đổi thư đã duyệt")
    void scheduledContentIsFrozenAtScheduleTime() {
        String g = "g" + uid();
        contact(g);
        User mkt = marketing();
        String group = "grp-" + uid();
        Integer templateId = templateService.create(new SaveTemplate("Mẫu cũ " + uid(), CrmTemplateKind.CAMPAIGN,
                "Tiêu đề cũ", "Thân cũ", CrmTemplateLayout.NEWSLETTER, "vi", group, "Preheader cũ", null, null,
                "Nút cũ", "https://moovpark.com/old"), mkt.getId()).id();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Chốt", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        LocalDateTime marketTime = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(10);
        draftService.schedule(draft.id(), new ScheduleCampaign(marketTime, 1, "sched-" + uid()), mkt.getId());

        // Đổi toàn bộ khung sau khi đã hẹn giờ.
        templateService.update(templateId, new SaveTemplate("Mẫu mới " + uid(), CrmTemplateKind.CAMPAIGN,
                "Tiêu đề mới", "Thân mới", CrmTemplateLayout.NEWSLETTER, "en", group, "Preheader mới", null, null,
                "Nút mới", "https://moovpark.com/new"));
        assertTrue(draftService.queueDueScheduled(LocalDateTime.now(ZoneOffset.UTC).plusDays(1)) >= 1);

        CrmMessage message = messageRepository.findByCampaignId(draft.id()).get(0);
        assertEquals("Tiêu đề cũ", message.getSubject());
        assertTrue(message.getHtml().contains("Thân cũ"));
        assertTrue(message.getHtml().contains("Preheader cũ"));
        assertTrue(message.getHtml().contains("Nút cũ"));
        assertFalse(message.getHtml().contains("Thân mới"));
        assertFalse(message.getHtml().contains("Nút mới"));
    }

    @Test
    @DisplayName("Hai request hẹn giờ song song cùng scheduleRequestId: một thắng, một nhận 409 nghiệp vụ")
    void scheduleRequestIdRaceReturnsBusinessConflict() throws Exception {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("SchedRace-" + uid());
        User mkt = marketing();
        CampaignView one = draftService.createDraft(new SaveCampaignDraft("Một", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        CampaignView two = draftService.createDraft(new SaveCampaignDraft("Hai", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        String key = "sched-race-" + uid();
        LocalDateTime at = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = pool.submit(() -> {
                start.await();
                try {
                    draftService.schedule(one.id(), new ScheduleCampaign(at, 1, key), mkt.getId());
                    return "OK";
                } catch (ConflictException ex) {
                    return ex.getErrorCode();
                }
            });
            Future<String> second = pool.submit(() -> {
                start.await();
                try {
                    draftService.schedule(two.id(), new ScheduleCampaign(at, 1, key), mkt.getId());
                    return "OK";
                } catch (ConflictException ex) {
                    return ex.getErrorCode();
                }
            });
            start.countDown();
            List<String> outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter("OK"::equals).count());
            assertTrue(outcomes.contains("CRM_CAMPAIGN_SCHEDULE_CONFLICT"));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Preview chỉ dành cho DRAFT: campaign đã xếp hàng trả 409")
    void audiencePreviewRejectsNonDraft() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("PreviewState-" + uid());
        User mkt = marketing();
        CampaignView campaign = campaignService.create(new CreateCampaign("Đã xếp", templateId, group(g), 1),
                mkt.getId());

        ConflictException ex = assertThrows(ConflictException.class,
                () -> draftService.audiencePreview(campaign.id(), mkt.getId()));
        assertEquals("CRM_CAMPAIGN_NOT_DRAFT", ex.getErrorCode());
    }

    @Test
    @DisplayName("Race tần suất: hai campaign cùng khách chạy song song, chỉ một xếp hàng được")
    void frequencyCapRaceLetsOnlyOneCampaignQueue() throws Exception {
        String g = "g" + uid();
        contact(g);
        contact(g);
        contact(g);
        Integer templateId = campaignTemplate("FreqRace-" + uid());
        User mkt = marketing();
        CampaignView one = draftService.createDraft(new SaveCampaignDraft("Một", templateId, group(g), null,
                "VN", 3, "draft-" + uid()), mkt.getId());
        CampaignView two = draftService.createDraft(new SaveCampaignDraft("Hai", templateId, group(g), null,
                "VN", 3, "draft-" + uid()), mkt.getId());
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = pool.submit(() -> {
                start.await();
                try {
                    draftService.sendDraft(one.id(), mkt.getId());
                    return true;
                } catch (BusinessException ex) {
                    assertEquals("CRM_CAMPAIGN_NO_RECIPIENTS", ex.getErrorCode());
                    return false;
                }
            });
            Future<Boolean> second = pool.submit(() -> {
                start.await();
                try {
                    draftService.sendDraft(two.id(), mkt.getId());
                    return true;
                } catch (BusinessException ex) {
                    assertEquals("CRM_CAMPAIGN_NO_RECIPIENTS", ex.getErrorCode());
                    return false;
                }
            });
            start.countDown();
            List<Boolean> outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter(Boolean::booleanValue).count());
            assertEquals(3, messageRepository.findByCampaignId(one.id()).size()
                            + messageRepository.findByCampaignId(two.id()).size(),
                    "chỉ một campaign được tạo thư, không gửi trùng 3 khách");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("POST /campaigns cũ cũng tôn trọng trần 1 khách/7 ngày")
    void legacyCreateRespectsFrequencyCap() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("LegacyFreq-" + uid());
        User mkt = marketing();
        campaignService.create(new CreateCampaign("Một", templateId, group(g), 1), mkt.getId());

        var preview = campaignService.preview(new PreviewCampaign(templateId, group(g)));
        assertEquals(1, preview.matching());
        assertEquals(0, preview.eligible());
        assertEquals(1, preview.frequencyCapped());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> campaignService.create(new CreateCampaign("Hai", templateId, group(g), 1), mkt.getId()));
        assertEquals("CRM_CAMPAIGN_NO_RECIPIENTS", ex.getErrorCode());
    }

    @Test
    @DisplayName("Path cũ ghi exclusion FREQUENCY_CAP khi excluded_count đã trừ khách vừa nhận")
    void legacyCreateRecordsFrequencyExclusion() {
        String g = "g" + uid();
        String oldTag = "old-" + uid();
        CrmContact recent = contact(g);
        contactService.setTags(recent.getId(), Set.of(g, oldTag));
        contact(g); // người mới, chưa nhận gì
        Integer templateId = campaignTemplate("LegacyExcl-" + uid());
        User mkt = marketing();
        campaignService.create(new CreateCampaign("A", templateId, group(oldTag), 1), mkt.getId());

        CampaignView second = campaignService.create(new CreateCampaign("B", templateId, group(g), 1), mkt.getId());

        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM crm_campaign_exclusions
                WHERE campaign_id = ? AND reason_code = 'FREQUENCY_CAP'
                """, Integer.class, second.id()));
    }

    @Test
    @DisplayName("Huỷ chiến dịch: marketing khác nhận 404, creator/admin huỷ được")
    void onlyCreatorOrAdminCanCancelCampaign() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("CancelOwner-" + uid());
        User creator = marketing();
        User other = marketing();
        CampaignView campaign = campaignService.create(new CreateCampaign("Của tôi", templateId, group(g), 1),
                creator.getId());

        assertThrows(ResourceNotFoundException.class, () -> campaignService.cancel(campaign.id(), other.getId()));
        assertEquals(CrmCampaignStatus.QUEUED, campaignService.get(campaign.id()).status());
        assertEquals(CrmCampaignStatus.CANCELLED, campaignService.cancel(campaign.id(), creator.getId()).status());

        String g2 = "g" + uid();
        contact(g2);
        CampaignView another = campaignService.create(new CreateCampaign("Admin huỷ", templateId, group(g2), 1),
                creator.getId());
        assertEquals(CrmCampaignStatus.CANCELLED,
                campaignService.cancel(another.id(), sysAdmin().getId()).status(), "SYSTEM_ADMIN huỷ được");
    }

    @Test
    @DisplayName("Thiếu biến: preview eligible = số thư thực gửi, expectedCount không lệch, exclusion MISSING_VARIABLES")
    void missingVariableIsExcludedFromEligibleAndQueue() {
        String g = "g" + uid();
        seedContact(g, "VN", "Lan", CrmConsent.GRANTED, true, null);
        seedContact(g, "VN", null, CrmConsent.GRANTED, true, null);
        Integer templateId = campaignTemplate("Missing-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Missing", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());

        var preview = draftService.audiencePreview(draft.id());
        assertEquals(2, preview.matching());
        assertEquals(1, preview.eligible());
        assertEquals(1, preview.missingVariables());
        assertFalse(preview.stale());

        draftService.sendDraft(draft.id(), mkt.getId());
        assertEquals(1, messageRepository.findByCampaignId(draft.id()).size());
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM crm_campaign_exclusions
                WHERE campaign_id = ? AND reason_code = 'MISSING_VARIABLES'
                """, Integer.class, draft.id()));
    }

    @Test
    @DisplayName("Lưu trữ mẫu sau hẹn giờ vẫn gửi được bằng snapshot")
    void archivedTemplateAfterScheduleStillQueues() {
        String g = "g" + uid();
        contact(g);
        User mkt = marketing();
        Integer templateId = campaignTemplate("Archive-" + uid());
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Archive", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        draftService.schedule(draft.id(), new ScheduleCampaign(
                LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(10), 1, "sched-" + uid()), mkt.getId());
        templateService.archive(templateId);

        assertTrue(draftService.queueDueScheduled(LocalDateTime.now(ZoneOffset.UTC).plusDays(1)) >= 1);
        assertEquals(1, messageRepository.findByCampaignId(draft.id()).size());
    }

    @Test
    @DisplayName("Gửi ngay: draft chưa xác nhận expectedCount bị chặn 409; xác nhận rồi gửi được")
    void sendDraftRequiresExpectedCount() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Expected-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Chưa xác nhận", templateId, group(g), null,
                "VN", null, "draft-" + uid()), mkt.getId());

        ConflictException blocked = assertThrows(ConflictException.class,
                () -> draftService.sendDraft(draft.id(), mkt.getId()));
        assertEquals("CRM_CAMPAIGN_EXPECTED_REQUIRED", blocked.getErrorCode());
        assertTrue(messageRepository.findByCampaignId(draft.id()).isEmpty());

        draftService.updateDraft(draft.id(), new UpdateCampaignDraft("Đã xác nhận", templateId, group(g), null,
                "VN", 1), mkt.getId());
        draftService.sendDraft(draft.id(), mkt.getId());
        assertEquals(1, messageRepository.findByCampaignId(draft.id()).size());
    }

    @Test
    @DisplayName("Trần tần suất: chiến dịch thứ hai không lấy khách vừa được chiến dịch một xếp hàng")
    void frequencyCapCountsQueuedCampaignMail() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Tần suất-" + uid());
        User mkt = marketing();
        String firstKey = "draft-" + uid();
        String secondKey = "draft-" + uid();
        CampaignView first = draftService.createDraft(new SaveCampaignDraft("Một", templateId, group(g), null,
                "VN", 1, firstKey), mkt.getId());
        draftService.sendDraft(first.id(), mkt.getId());

        CampaignView second = draftService.createDraft(new SaveCampaignDraft("Hai", templateId, group(g), null,
                "VN", 1, secondKey), mkt.getId());
        BusinessException ex = assertThrows(BusinessException.class,
                () -> draftService.sendDraft(second.id(), mkt.getId()));

        assertEquals("CRM_CAMPAIGN_NO_RECIPIENTS", ex.getErrorCode());
        assertTrue(messageRepository.findByCampaignId(second.id()).isEmpty());
        assertEquals(CrmCampaignStatus.DRAFT, campaignService.get(second.id()).status());
    }

    @Test
    @DisplayName("Hẹn giờ: chưa tới hạn thì job không xếp hàng; tới hạn mới tạo thư")
    void scheduledCampaignIsNotQueuedBeforeDueTime() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Chưa tới hạn-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Chờ", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        LocalDateTime marketTime = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(20);
        draftService.schedule(draft.id(), new ScheduleCampaign(marketTime, 1, "sched-" + uid()), mkt.getId());

        assertEquals(0, draftService.queueDueScheduled(LocalDateTime.now(ZoneOffset.UTC)));
        assertTrue(messageRepository.findByCampaignId(draft.id()).isEmpty());
        assertEquals(CrmCampaignStatus.DRAFT, campaignService.get(draft.id()).status());
    }

    @Test
    @DisplayName("Múi giờ: giờ thị trường đổi sang UTC; DST gap/overlap theo policy cố định")
    void convertsMarketTimeToUtcWithDstPolicy() {
        ZoneId newYork = ZoneId.of("America/New_York");

        // 2026-03-08 02:30 không tồn tại (gap): Java dời tới 03:30 EDT = 07:30 UTC.
        assertEquals(LocalDateTime.of(2026, 3, 8, 7, 30),
                CrmCampaignDraftService.toUtc(LocalDateTime.of(2026, 3, 8, 2, 30), newYork));
        // 2026-11-01 01:30 lặp lại (overlap): chọn offset sớm hơn (-04:00) = 05:30 UTC.
        assertEquals(LocalDateTime.of(2026, 11, 1, 5, 30),
                CrmCampaignDraftService.toUtc(LocalDateTime.of(2026, 11, 1, 1, 30), newYork));
    }

    @Test
    @DisplayName("Thị trường chưa cấu hình bị từ chối lúc tạo nháp, không fallback VN")
    void rejectsUnconfiguredMarket() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("JP-" + uid());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> draftService.createDraft(new SaveCampaignDraft("JP", templateId, group(g), null,
                        "JP", 1, "draft-" + uid()), 1));
        assertEquals("CRM_CAMPAIGN_COUNTRY_UNSUPPORTED", ex.getErrorCode());
    }

    @Test
    @DisplayName("Scope người bấm: email preview/gửi thử không đọc được khách ngoài vùng của người bấm")
    void previewAndTestUseActorScope() {
        String g = "g" + uid();
        contact(g);
        CrmContact outside = seedContact(g, "SG", "Lan", CrmConsent.GRANTED, true, null);
        Integer templateId = campaignTemplate("Scope-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Scope", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        CrmScope narrow = new CrmScope(CrmScope.Level.COUNTRIES, Set.of("VN"), mkt.getId(), List.of(), Set.of(), false);

        assertThrows(ResourceNotFoundException.class,
                () -> draftService.emailPreview(draft.id(), outside.getId(), narrow));
        assertThrows(ResourceNotFoundException.class,
                () -> draftService.sendTest(draft.id(), new TestCampaign(outside.getId()), mkt.getId(),
                        "mkt-" + uid() + "@test.local", narrow));
    }

    @Test
    @DisplayName("Chỉ creator hoặc admin sửa/xoá draft; marketing khác nhận 404")
    void onlyCreatorOrAdminCanChangeDraft() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Owner-" + uid());
        User creator = marketing();
        User other = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Của tôi", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), creator.getId());

        assertThrows(ResourceNotFoundException.class,
                () -> draftService.updateDraft(draft.id(), new UpdateCampaignDraft("Sửa trộm", templateId,
                        group(g), null, "VN", 1), other.getId()));
        assertThrows(ResourceNotFoundException.class, () -> draftService.deleteDraft(draft.id(), other.getId()));
        assertThrows(ResourceNotFoundException.class,
                () -> draftService.schedule(draft.id(), new ScheduleCampaign(
                        LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(1), 1, "sched-" + uid()), other.getId()));
        CampaignView adminUpdated = draftService.updateDraft(draft.id(), new UpdateCampaignDraft("Admin sửa", templateId,
                group(g), null, "VN", 1), sysAdmin().getId());
        assertEquals("Admin sửa", adminUpdated.name(), "SYSTEM_ADMIN sửa được draft người khác");
        assertNotNull(campaignRepository.findById(draft.id()).orElse(null), "draft vẫn còn sau các lần bị chặn");
    }

    @Test
    @DisplayName("Bộ lọc đã lưu giữ mine/unassigned, không biến thành toàn bộ phạm vi")
    void savedViewKeepsMineAndUnassigned() {
        String g = "g" + uid();
        User mkt = marketing();
        seedContact(g, "VN", "Lan", CrmConsent.GRANTED, true, null, mkt.getId());
        seedContact(g, "VN", "Lan", CrmConsent.GRANTED, true, null, null);
        Integer templateId = campaignTemplate("View-" + uid());
        var mineView = savedViewService.create(mkt.getId(), "Của tôi " + uid(),
                new SavedFilter(null, null, null, null, g, true, null, null));
        var unassignedView = savedViewService.create(mkt.getId(), "Chưa gán " + uid(),
                new SavedFilter(null, null, null, null, g, null, true, null));

        CampaignView mineDraft = draftService.createDraft(new SaveCampaignDraft("Mine", templateId, null,
                mineView.id(), "VN", 1, "draft-" + uid()), mkt.getId());
        CampaignView freeDraft = draftService.createDraft(new SaveCampaignDraft("Free", templateId, null,
                unassignedView.id(), "VN", 1, "draft-" + uid()), mkt.getId());

        assertEquals(1, draftService.audiencePreview(mineDraft.id()).matching(), "mine=true chỉ lấy khách của tôi");
        assertEquals(1, draftService.audiencePreview(mineDraft.id()).sample().size());
        assertEquals(1, draftService.audiencePreview(freeDraft.id()).matching(), "unassigned=true chỉ lấy khách chưa gán");
        assertEquals(1, draftService.audiencePreview(freeDraft.id()).sample().size());
    }

    @Test
    @DisplayName("clientRequestId idempotent theo actor+payload; khác actor/payload là 409")
    void clientRequestIdIsIdempotentAndActorScoped() throws Exception {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Idem-" + uid());
        User mkt = marketing();
        String key = "race-" + uid();
        SaveCampaignDraft request = new SaveCampaignDraft("Idem", templateId, group(g), null, "VN", 1, key);

        Integer first = draftService.createDraft(request, mkt.getId()).id();
        Integer second = draftService.createDraft(request, mkt.getId()).id();
        assertEquals(first, second);
        assertThrows(ConflictException.class, () -> draftService.createDraft(
                new SaveCampaignDraft("Khác", templateId, group(g), null, "VN", 1, key), mkt.getId()));
        assertThrows(ConflictException.class, () -> draftService.createDraft(request, marketing().getId()));

        String concurrentKey = "race2-" + uid();
        SaveCampaignDraft concurrent = new SaveCampaignDraft("Race", templateId, group(g), null, "VN", 1, concurrentKey);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> one = pool.submit(() -> {
                start.await();
                return draftService.createDraft(concurrent, mkt.getId()).id();
            });
            Future<Integer> two = pool.submit(() -> {
                start.await();
                return draftService.createDraft(concurrent, mkt.getId()).id();
            });
            start.countDown();
            assertEquals(one.get(30, TimeUnit.SECONDS), two.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Gửi thử lỗi: ghi TEST_SEND_FAILED, không tiêu quota TEST_SEND")
    void failedTestSendDoesNotConsumeQuota() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Fail-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Thử lỗi", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        long before = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
        long failedBefore = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND_FAILED, LocalDate.now().atStartOfDay());
        when(mailGateway.send(any())).thenThrow(new MailGatewayException("provider down", true));

        BusinessException ex = assertThrows(BusinessException.class, () -> draftService.sendTest(
                draft.id(), new TestCampaign(null), mkt.getId(), "mkt-" + uid() + "@test.local"));

        assertEquals("CRM_TEST_SEND_FAILED", ex.getErrorCode());
        assertEquals(before, auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay()));
        assertEquals(failedBefore + 1, auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND_FAILED, LocalDate.now().atStartOfDay()));
    }

    @Test
    @DisplayName("Huỷ draft đã hẹn giờ: CANCELLED, bỏ lịch, job không gửi")
    void cancellingScheduledDraftClearsSchedule() {
        String g = "g" + uid();
        contact(g);
        Integer templateId = campaignTemplate("Cancel-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Huỷ", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        String scheduleKey = "sched-" + uid();
        draftService.schedule(draft.id(), new ScheduleCampaign(
                LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(1), 1, scheduleKey), mkt.getId());

        CampaignView cancelled = campaignService.cancel(draft.id(), mkt.getId());
        draftService.queueDueScheduled(LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertEquals(CrmCampaignStatus.CANCELLED, cancelled.status());
        assertEquals(CrmCampaignStatus.CANCELLED, campaignService.get(draft.id()).status());
        assertNull(campaignService.get(draft.id()).scheduledAt());
        assertTrue(messageRepository.findByCampaignId(draft.id()).isEmpty());
        assertNull(campaignRepository.findById(draft.id()).orElseThrow().getScheduleRequestId());

        // Huỷ xoá schedule_request_id: đặt lịch lại với cùng key không bị unique index chặn.
        CampaignView retry = draftService.createDraft(new SaveCampaignDraft("Huỷ lại", templateId, group(g), null,
                "VN", 1, "draft-" + uid()), mkt.getId());
        assertNotNull(draftService.schedule(retry.id(), new ScheduleCampaign(
                LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(1), 1, scheduleKey), mkt.getId()).scheduledAt());
    }

    @Test
    @DisplayName("Batch: 5000 người nhận vẫn tạo đủ 5000 thư trong một lần xếp hàng")
    void queuesFiveThousandRecipientsAtCap() {
        String g = "g" + uid();
        List<CrmContact> contacts = java.util.stream.IntStream.range(0, 5000)
                .mapToObj(i -> CrmContact.builder()
                        .email("big-" + uid() + "-" + i + "@example.com")
                        .centerName("TT big " + i)
                        .contactName("Lan " + i)
                        .province("Hà Nội")
                        .country("VN")
                        .source(CrmSource.MANUAL)
                        .marketingConsent(CrmConsent.GRANTED)
                        .consentBasis("Khách đồng ý qua email")
                        .consentAt(LocalDateTime.now().minusDays(1))
                        .tags(new java.util.HashSet<>(Set.of(g)))
                        .build())
                .toList();
        contactRepository.saveAll(contacts);
        Integer templateId = campaignTemplate("Big-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("5000", templateId, group(g), null,
                "VN", 5000, "draft-" + uid()), mkt.getId());

        long started = System.nanoTime();
        draftService.sendDraft(draft.id(), mkt.getId());
        long elapsedMs = (System.nanoTime() - started) / 1_000_000;

        // CI dùng PostgreSQL nhúng và máy ảo; đo riêng phần queue (không tính seed) để bắt hồi quy N+1/lock từng contact.
        System.out.println("[CRM-CAMPAIGN] queue 5000 recipients=" + elapsedMs + "ms");
        assertTrue(elapsedMs < 12_000, "Queue 5000 người nhận quá chậm: " + elapsedMs + "ms");
        assertEquals(5000, messageRepository.findByCampaignId(draft.id()).size());
    }

    @Test
    @DisplayName("Preview trên trần: eligible đúng 5001, báo overLimit, chỉ dựng mẫu 5 người")
    void previewReportsOverLimitWithoutRenderingEveryone() {
        String g = "g" + uid();
        List<CrmContact> contacts = java.util.stream.IntStream.range(0, 5001)
                .mapToObj(i -> CrmContact.builder()
                        .email("over-" + uid() + "-" + i + "@example.com")
                        .centerName("TT over " + i)
                        .contactName("Lan " + i)
                        .province("Hà Nội")
                        .country("VN")
                        .source(CrmSource.MANUAL)
                        .marketingConsent(CrmConsent.GRANTED)
                        .consentBasis("Khách đồng ý qua email")
                        .consentAt(LocalDateTime.now().minusDays(1))
                        .tags(new java.util.HashSet<>(Set.of(g)))
                        .build())
                .toList();
        contactRepository.saveAll(contacts);
        Integer templateId = campaignTemplate("Over-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("Over", templateId, group(g), null,
                "VN", 5001, "draft-" + uid()), mkt.getId());

        var preview = draftService.audiencePreview(draft.id());

        assertEquals(5001, preview.eligible());
        assertTrue(preview.overLimit());
        assertEquals(5, preview.sample().size());
        assertEquals(5000, preview.maxRecipients());
        assertFalse(preview.stale());
    }

    @Test
    @DisplayName("5001 người, 1 người thiếu biến: eligible=5000, không còn overLimit")
    void oneMissingVariableBringsFiveThousandOneUnderLimit() {
        String g = "g" + uid();
        List<CrmContact> contacts = java.util.stream.IntStream.range(0, 5001)
                .mapToObj(i -> CrmContact.builder()
                        .email("over-miss-" + uid() + "-" + i + "@example.com")
                        .centerName("TT over miss " + i)
                        .contactName(i == 0 ? null : "Lan " + i)
                        .province("Hà Nội")
                        .country("VN")
                        .source(CrmSource.MANUAL)
                        .marketingConsent(CrmConsent.GRANTED)
                        .consentBasis("Khách đồng ý qua email")
                        .consentAt(LocalDateTime.now().minusDays(1))
                        .tags(new java.util.HashSet<>(Set.of(g)))
                        .build())
                .toList();
        contactRepository.saveAll(contacts);
        Integer templateId = campaignTemplate("OverMiss-" + uid());
        User mkt = marketing();
        CampaignView draft = draftService.createDraft(new SaveCampaignDraft("OverMiss", templateId, group(g), null,
                "VN", 5000, "draft-" + uid()), mkt.getId());

        var preview = draftService.audiencePreview(draft.id());

        assertEquals(5001, preview.matching());
        assertEquals(5000, preview.eligible());
        assertEquals(1, preview.missingVariables());
        assertFalse(preview.overLimit());
        assertFalse(preview.stale());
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
