package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.TestTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ConflictException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.integration.resend.MailGatewayException;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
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
import java.util.List;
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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Phase 5: lọc mẫu, metadata biến, thống kê dùng mẫu và nhân bản. */
@SpringBootTest
@ActiveProfiles("test")
class CrmTemplateIT {

    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired UserRepository userRepository;
    @Autowired EntityManager entityManager;
    @Autowired JdbcTemplate jdbc;

    @MockBean MailGateway mailGateway;

    private String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private SaveTemplate template(String name, CrmTemplateKind kind, CrmTemplateLayout layout, String locale, String group) {
        return new SaveTemplate(name, kind, "Tiêu đề " + name, "Nội dung {{contact_name|anh/chị}}", layout, locale, group,
                null, null, null, null, null);
    }

    @Test
    @DisplayName("Lọc theo kind/khung/locale/nhóm/từ khoá/kho lưu trữ; không page vẫn trả mảng")
    void filtersAndKeepsArrayShim() {
        String token = "tok" + uid();
        var campaign = templateService.create(template("Alpha " + token, CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-a-" + token), 1);
        var letter = templateService.create(template("Beta " + token, CrmTemplateKind.ONE_TO_ONE,
                CrmTemplateLayout.LETTER, "en", "grp-b-" + token), 1);
        var archived = templateService.create(template("Gamma " + token, CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-c-" + token), 1);
        templateService.archive(archived.id());

        var byKind = templateService.page(new CrmTemplateService.TemplateFilter(CrmTemplateKind.CAMPAIGN, null,
                null, null, token, false), 0, 50);
        assertEquals(1, byKind.total());
        assertEquals(campaign.id(), byKind.items().get(0).id());

        var byMarket = templateService.list(new CrmTemplateService.TemplateFilter(null, null,
                "vi", "grp-a-" + token, token, false));
        assertEquals(1, byMarket.size());
        assertEquals(campaign.id(), byMarket.get(0).id());

        // Web có thể gửi kind=newsletter/newletter (khung) hoặc layout=newsletter, đều phải nhận chữ thường.
        var parsed = CrmTemplateService.parseFilter("newsletter", null, "vi", null, token, false);
        assertEquals(CrmTemplateLayout.NEWSLETTER, parsed.layout());
        var parsedByLayout = CrmTemplateService.parseFilter(null, "newsletter", "vi", null, token, false);
        assertEquals(CrmTemplateLayout.NEWSLETTER, parsedByLayout.layout());
        var byLayout = templateService.page(parsed, 0, 50);
        assertEquals(1, byLayout.total());
        assertEquals(campaign.id(), byLayout.items().get(0).id());

        var archivedPage = templateService.page(new CrmTemplateService.TemplateFilter(null, null,
                null, null, token, true), 0, 50);
        assertEquals(1, archivedPage.total());
        assertEquals(archived.id(), archivedPage.items().get(0).id());
        assertNotNull(archivedPage.items().get(0).archivedAt());

        assertFalse(templateService.list().stream().anyMatch(t -> t.id().equals(archived.id())),
                "GET /templates cũ chỉ trả mẫu đang dùng");
        assertTrue(templateService.list().stream().anyMatch(t -> t.id().equals(letter.id())));
    }

    @Test
    @DisplayName("Danh sách biến khớp đúng biến renderer và có metadata cho trình soạn")
    void variablesComeFromRenderer() {
        var variables = templateService.variables();

        assertEquals(CrmTemplateRenderer.VARIABLES, variables.stream().map(v -> v.name()).toList());
        assertFalse(variables.isEmpty());
        assertTrue(variables.stream().allMatch(v -> v.group() != null && !v.group().isBlank()
                && v.description() != null && !v.description().isBlank()
                && v.example() != null && !v.example().isBlank()));
        assertTrue(variables.stream().anyMatch(v -> v.required()));
    }

    @Test
    @DisplayName("Thống kê mẫu đếm chiến dịch, thư chiến dịch, thư 1:1 và chiến dịch đang chạy")
    void statsCountUsage() {
        String token = uid();
        var template = templateService.create(template("Stats " + token, CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-stats-" + token), 1);
        CrmContact a = contact();
        CrmContact b = contact();
        CrmContact c = contact();
        CrmCampaign queued = campaign("Đang chạy " + token, template.id(), CrmCampaignStatus.QUEUED);
        CrmCampaign done = campaign("Xong " + token, template.id(), CrmCampaignStatus.DONE);
        campaign("Nháp " + token, template.id(), CrmCampaignStatus.DRAFT);
        message(a, queued, template.id(), null);
        message(b, queued, template.id(), null);
        message(c, done, template.id(), null);
        message(a, null, template.id(), LocalDateTime.now());
        message(b, null, template.id(), LocalDateTime.now());

        var stats = templateService.stats(template.id());

        assertEquals(3, stats.campaignUses(), "3 chiến dịch dùng mẫu, kể cả nháp");
        assertEquals(3, stats.campaignMessages());
        assertEquals(2, stats.oneToOneUses());
        assertEquals(1, stats.activeCampaigns(), "chỉ QUEUED/SENDING đang chạy");
        assertNotNull(stats.lastUsedAt());
    }

    @Test
    @Transactional
    @DisplayName("Danh sách/detail trả stats sẵn; stats của trang lấy trong một câu SQL")
    void listAndDetailCarryStatsWithoutNPlusOne() {
        String token = uid();
        var template = templateService.create(template("StatsList " + token, CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-list-" + token), 1);
        CrmContact a = contact();
        CrmContact b = contact();
        CrmCampaign running = campaign("Đang chạy " + token, template.id(), CrmCampaignStatus.QUEUED);
        message(a, running, template.id(), null);
        message(b, null, template.id(), LocalDateTime.now());

        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        var page = templateService.page(new CrmTemplateService.TemplateFilter(null, null,
                null, null, token, false), 0, 20);

        assertEquals(1, page.total());
        var row = page.items().get(0);
        assertEquals(template.id(), row.id());
        assertEquals(1, row.stats().campaignUses());
        assertEquals(1, row.stats().campaignMessages());
        assertEquals(1, row.stats().oneToOneUses());
        assertEquals(1, row.stats().activeCampaigns());
        assertNotNull(row.stats().lastUsedAt());
        assertTrue(statistics.getPrepareStatementCount() <= 3,
                "list page + stats phải cố định câu SQL, thực tế=" + statistics.getPrepareStatementCount());

        templateService.archive(template.id());
        var detail = templateService.get(template.id());
        assertNotNull(detail.archivedAt(), "detail đọc được mẫu đã lưu trữ");
        assertEquals(1, detail.stats().campaignUses());
    }

    @Test
    @DisplayName("Revision: create=0, update tăng, expectedRevision cũ trả 409")
    void revisionRejectsStaleUpdate() {
        var created = templateService.create(template("Revision " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-rev-" + uid()), 1);
        assertEquals(0, created.revision());

        var updated = templateService.update(created.id(), saveWithRevision("Revision mới", "grp-rev", 0));
        assertEquals(1, updated.revision());

        ConflictException ex = assertThrows(ConflictException.class,
                () -> templateService.update(created.id(), saveWithRevision("Revision trộm", "grp-rev", 0)));
        assertEquals("CRM_TEMPLATE_CONFLICT", ex.getErrorCode());
    }

    @Test
    @DisplayName("Gửi thử mẫu: [TEST], audit TEST_SEND, không tạo message, rate limit 20/ngày")
    void templateTestSendAuditsAndRateLimits() {
        User mkt = marketing();
        CrmContact c = contact();
        var template = templateService.create(template("TestSend " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-test-" + uid()), mkt.getId());
        List<MailGateway.OutboundMail> sent = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            sent.add(inv.getArgument(0));
            return new MailGateway.SendResult("test_" + UUID.randomUUID());
        });
        long before = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());

        var result = templateService.sendTest(template.id(), new TestTemplate(c.getId()), mkt.getId(), mkt.getEmail(), CrmScope.global(mkt.getId()));

        assertTrue(sent.get(0).subject().startsWith("[TEST] "));
        assertFalse(result.realMail(), "provider log phải báo chưa gửi thật");
        assertEquals(1, sent.size());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM crm_messages WHERE template_id = ?",
                Integer.class, template.id()));
        assertEquals(before + 1, auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay()));

        for (int i = 1; i < CrmTemplateService.TEST_SENDS_PER_DAY; i++) {
            templateService.sendTest(template.id(), new TestTemplate(c.getId()), mkt.getId(), mkt.getEmail(), CrmScope.global(mkt.getId()));
        }
        var error = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> templateService.sendTest(template.id(), new TestTemplate(c.getId()), mkt.getId(), mkt.getEmail(), CrmScope.global(mkt.getId())));
        assertEquals("CRM_TEST_LIMIT", error.getErrorCode());
    }

    @Test
    @DisplayName("Gửi thử tới email tự chọn; danh sách nhiều địa chỉ bị từ chối; trống thì về email người bấm")
    void testSendHonoursChosenRecipient() {
        User mkt = marketing();
        var template = templateService.create(template("TestTo " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-testto-" + uid()), mkt.getId());
        List<MailGateway.OutboundMail> sent = new CopyOnWriteArrayList<>();
        when(mailGateway.send(any())).thenAnswer(inv -> {
            sent.add(inv.getArgument(0));
            return new MailGateway.SendResult("test_" + UUID.randomUUID());
        });
        var scope = CrmScope.global(mkt.getId());

        var chosen = templateService.sendTest(template.id(), new TestTemplate(null, "  reviewer@example.test "), mkt.getId(), mkt.getEmail(), scope);
        assertEquals("reviewer@example.test", sent.get(0).to());
        assertEquals("r***@example.test", chosen.to());

        templateService.sendTest(template.id(), new TestTemplate(null, " "), mkt.getId(), mkt.getEmail(), scope);
        assertEquals(mkt.getEmail().trim(), sent.get(1).to());

        for (String bad : new String[] {"a@x.test,b@y.test", "not-an-email", "a@x.test b@y.test"}) {
            var error = assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                    () -> templateService.sendTest(template.id(), new TestTemplate(null, bad), mkt.getId(), mkt.getEmail(), scope));
            assertEquals("CRM_TEST_EMAIL_INVALID", error.getErrorCode());
        }
        assertEquals(2, sent.size(), "địa chỉ sai không được gửi");
    }

    @Test
    @DisplayName("Hai update song song cùng expectedRevision: một thắng, một 409")
    void revisionRaceAllowsOnlyOneUpdate() throws Exception {
        var created = templateService.create(template("RaceRev " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-race-" + uid()), 1);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = pool.submit(() -> raceUpdate(created.id(), "Race A", start));
            Future<String> second = pool.submit(() -> raceUpdate(created.id(), "Race B", start));
            start.countDown();
            List<String> outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter("OK"::equals).count());
            assertTrue(outcomes.contains("CRM_TEMPLATE_CONFLICT"));
            assertEquals(1, templateService.get(created.id()).revision());
        } finally {
            pool.shutdownNow();
        }
    }

    private String raceUpdate(Integer id, String name, CountDownLatch start) {
        try {
            start.await();
            templateService.update(id, saveWithRevision(name, "grp-race", 0));
            return "OK";
        } catch (ConflictException ex) {
            return ex.getErrorCode();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "INTERRUPTED";
        }
    }

    @Test
    @DisplayName("Gửi thử với contactId ngoài CrmScope trả 404, không lộ email/PII")
    void templateTestRejectsContactOutsideScope() {
        User mkt = marketing();
        CrmContact outside = contact("SG");
        var template = templateService.create(template("Scope " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-scope-" + uid()), mkt.getId());
        CrmScope narrow = new CrmScope(CrmScope.Level.COUNTRIES, Set.of("VN"), mkt.getId(), List.of(), Set.of(), false);

        assertThrows(ResourceNotFoundException.class, () -> templateService.sendTest(template.id(),
                new TestTemplate(outside.getId()), mkt.getId(), mkt.getEmail(), narrow));
    }

    @Test
    @DisplayName("Gửi thử lỗi: TEST_SEND_FAILED, không tiêu quota TEST_SEND")
    void templateTestFailureDoesNotConsumeQuota() {
        User mkt = marketing();
        CrmContact c = contact();
        var template = templateService.create(template("TestFail " + uid(), CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-fail-" + uid()), mkt.getId());
        when(mailGateway.send(any())).thenThrow(new MailGatewayException("provider down", true));
        long before = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay());
        long failedBefore = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND_FAILED, LocalDate.now().atStartOfDay());

        BusinessException ex = assertThrows(BusinessException.class, () -> templateService.sendTest(template.id(),
                new TestTemplate(c.getId()), mkt.getId(), mkt.getEmail(), CrmScope.global(mkt.getId())));

        assertEquals("CRM_TEST_SEND_FAILED", ex.getErrorCode());
        assertEquals(before, auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND, LocalDate.now().atStartOfDay()));
        assertEquals(failedBefore + 1, auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                mkt.getId(), CrmAuditService.TEST_SEND_FAILED, LocalDate.now().atStartOfDay()));
    }

    @Test
    @DisplayName("Preview tôn trọng CrmScope: contact ngoài vùng/đã xoá trả 404, trong vùng + kho chưa gán render được")
    void previewRespectsScopeAndErasedContact() {
        User mkt = marketing();
        CrmContact vn = contact("VN");
        CrmContact sg = contact("SG");
        CrmContact erased = contact("VN");
        erased.setErasedAt(LocalDateTime.now());
        contactRepository.save(erased);
        CrmContact assignedElsewhere = contact("VN");
        assignedElsewhere.setOwnerUserId(marketing().getId());
        contactRepository.save(assignedElsewhere);
        CrmScope narrow = new CrmScope(CrmScope.Level.COUNTRIES, Set.of("VN"), mkt.getId(), List.of(), Set.of(), false);
        CrmScope salesRep = new CrmScope(CrmScope.Level.REP, Set.of(), mkt.getId() + 1000, List.of(), Set.of(), false);

        var inside = templateService.preview(new PreviewTemplate("Chào {{contact_name}}", "Xin chào", vn.getId()),
                mkt.getId(), narrow);
        assertTrue(inside.subject().contains("Lan"), "contact trong vùng phải render được");
        assertThrows(ResourceNotFoundException.class, () -> templateService.preview(
                new PreviewTemplate("Chào", "Nội dung", sg.getId()), mkt.getId(), narrow));
        assertThrows(ResourceNotFoundException.class, () -> templateService.preview(
                new PreviewTemplate("Chào", "Nội dung", erased.getId()), mkt.getId(), narrow));
        // UAT 10.2.1: sales không vùng thấy kho lead chưa gán, nhưng vẫn không thấy contact đã gán cho người khác.
        assertTrue(templateService.preview(new PreviewTemplate("Chào {{contact_name}}", "Xin chào", vn.getId()),
                mkt.getId(), salesRep).subject().contains("Lan"));
        assertThrows(ResourceNotFoundException.class, () -> templateService.preview(
                new PreviewTemplate("Chào", "Nội dung", assignedElsewhere.getId()), mkt.getId(), salesRep));
    }

    @Test
    @DisplayName("Nhân bản tạo mẫu mới, giữ khung/ngôn ngữ/nhóm, không sửa bản gốc, có audit")
    void duplicateKeepsSourceAndAudits() {
        String token = uid();
        var source = templateService.create(template("Gốc " + token, CrmTemplateKind.CAMPAIGN,
                CrmTemplateLayout.NEWSLETTER, "vi", "grp-dup-" + token), 1);
        long before = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                1, CrmAuditService.TEMPLATE_DUPLICATED, LocalDateTime.now().minusMinutes(1).toLocalDate().atStartOfDay());

        var copy = templateService.duplicate(source.id(), 1);
        var copy2 = templateService.duplicate(source.id(), 1);
        var sourceAfter = templateService.list().stream().filter(t -> t.id().equals(source.id())).findFirst().orElseThrow();

        assertNotEquals(source.id(), copy.id());
        assertNotEquals(copy.id(), copy2.id(), "nhân bản lần hai vẫn tạo dòng mới, không vi phạm unique");
        assertEquals(source.name() + " (bản sao)", copy.name());
        assertEquals(source.kind(), copy.kind());
        assertEquals(source.layout(), copy.layout());
        assertEquals(source.locale(), copy.locale());
        assertEquals(source.groupKey(), copy.groupKey());
        assertEquals(source.subject(), copy.subject());
        assertEquals(source.bodyMarkdown(), copy.bodyMarkdown());
        assertEquals(source.name(), sourceAfter.name(), "bản gốc không bị đổi tên");
        assertEquals(source.bodyMarkdown(), sourceAfter.bodyMarkdown());
        long after = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                1, CrmAuditService.TEMPLATE_DUPLICATED, LocalDateTime.now().minusMinutes(1).toLocalDate().atStartOfDay());
        assertEquals(before + 2, after);
    }

    private User marketing() {
        return userRepository.save(User.builder()
                .username("tpl-mkt-" + uid() + "@test.local")
                .email("tpl-mkt-" + uid() + "@test.local")
                .password("{noop}x").fullName("MKT").isActive(true)
                .roles(Set.of(UserRole.SYSTEM_MARKETING)).build());
    }

    private SaveTemplate saveWithRevision(String name, String group, Integer expectedRevision) {
        return new SaveTemplate(name, CrmTemplateKind.CAMPAIGN, "Tiêu đề " + name,
                "Nội dung {{contact_name|anh/chị}}", CrmTemplateLayout.NEWSLETTER, "vi", group,
                null, null, null, null, null, expectedRevision);
    }

    private CrmContact contact() {
        return contact("VN");
    }

    private CrmContact contact(String country) {
        return contactRepository.save(CrmContact.builder()
                .email("tpl-" + uid() + "@example.com")
                .centerName("TT " + uid())
                .contactName("Lan")
                .province("Hà Nội")
                .country(country)
                .source(CrmSource.MANUAL)
                .marketingConsent(CrmConsent.GRANTED)
                .build());
    }

    private CrmCampaign campaign(String name, Integer templateId, CrmCampaignStatus status) {
        return campaignRepository.save(CrmCampaign.builder()
                .name(name).templateId(templateId).filters("{}").status(status).createdByUserId(1).build());
    }

    private void message(CrmContact contact, CrmCampaign campaign, Integer templateId, LocalDateTime sentAt) {
        messageRepository.save(CrmMessage.builder()
                .contactId(contact.getId())
                .campaignId(campaign == null ? null : campaign.getId())
                .templateId(templateId)
                .direction(CrmMessageDirection.OUT)
                .status(CrmMessageStatus.SENT)
                .fromAddress("news@test.local")
                .subject("Thư thử")
                .sentAt(sentAt)
                .build());
    }
}
