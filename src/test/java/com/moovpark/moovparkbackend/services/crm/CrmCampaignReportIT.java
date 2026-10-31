package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.RecipientPage;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.RecipientRow;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import com.moovpark.moovparkbackend.services.crm.CrmCampaignReportService.RecipientStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Báo cáo chiến dịch (Q.3): ai nhận, ai chưa nhận và vì sao, người bị loại, theo domain, danh sách lọc, file CSV. */
@SpringBootTest
@ActiveProfiles("test")
class CrmCampaignReportIT {

    @Autowired CrmContactService contactService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmCampaignReportService reportService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmWebhookService webhookService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;

    @MockBean MailGateway mailGateway;

    /** Chiến dịch do test tạo qua {@link #scenario()}, để dọn sau mỗi test (xem {@link #releaseSentMessages()}). */
    private final java.util.List<Integer> scenarioCampaigns = new java.util.ArrayList<>();

    /**
     * DB test dùng chung giữa các lớp test. {@code CrmDeliverabilityGuard} tính tỷ lệ bounce trên mọi thư đã gửi 7 ngày
     * gần nhất và chỉ đánh giá khi có từ 50 thư (min-sample); quá ngưỡng 3% thì tạm dừng mọi chiến dịch. Vài thư bounce của
     * các test ở đây cộng với thư gửi thêm đủ để vượt mốc 50 và làm CrmOutboxIT (chạy sau) không gửi được. Đưa thư của
     * từng test về FAILED (không thuộc nhóm đã gửi) để mỗi test không đổi mẫu số hay tử số của guard.
     */
    @org.junit.jupiter.api.AfterEach
    void releaseSentMessages() {
        for (Integer id : scenarioCampaigns) {
            sql("UPDATE crm_messages SET status = 'FAILED' WHERE campaign_id = ? AND status IN ('SENT','DELIVERED','BOUNCED','COMPLAINED')", id);
        }
        scenarioCampaigns.clear();
    }

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact contact(String group, String center) {
        var d = contactService.create(new CreateContact("rp-" + uid() + "@example.com", center, "Lan", null, "HN", "VN", "test"));
        contactService.setTags(d.id(), Set.of(group));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    private void sql(String statement, Object... args) {
        jdbc.update(statement, args);
    }

    private void event(String type, String providerId, String extraData) {
        webhookService.handle("msg_" + uid(), "{\"type\":\"" + type + "\",\"created_at\":\"2026-10-28T05:00:00Z\",\"data\":{\"email_id\":\""
                + providerId + "\"" + extraData + "}}");
    }

    private CrmMessage messageOf(CampaignView campaign, CrmContact contact) {
        return messageRepository.findByCampaignId(campaign.id()).stream()
                .filter(m -> m.getContactId().equals(contact.getId())).findFirst().orElseThrow();
    }

    /** Nhóm 3 khách đủ điều kiện (a, b, c) + 4 khách khớp bộ lọc nhưng bị loại với 4 lý do khác nhau. */
    private record Scenario(String group, CampaignView campaign, CrmContact a, CrmContact b, CrmContact c) {}

    private Scenario scenario() {
        String g = "g" + uid();
        CrmContact a = contact(g, "TT A " + uid());
        CrmContact b = contact(g, "TT B " + uid());
        CrmContact c = contact(g, "TT C " + uid());
        CrmContact unsub = contact(g, "TT Huỷ " + uid());
        CrmContact noConsent = contact(g, "TT Chưa đồng ý " + uid());
        CrmContact withdrawn = contact(g, "TT Rút " + uid());
        CrmContact bounced = contact(g, "TT Bounce " + uid());
        sql("UPDATE crm_contacts SET unsubscribed_at = now() WHERE id = ?", unsub.getId());
        sql("UPDATE crm_contacts SET marketing_consent = 'NOT_GIVEN' WHERE id = ?", noConsent.getId());
        sql("UPDATE crm_contacts SET marketing_consent = 'WITHDRAWN' WHERE id = ?", withdrawn.getId());
        sql("UPDATE crm_contacts SET bounced_at = now() WHERE id = ?", bounced.getId());

        Integer templateId = templateService.create(new SaveTemplate("Rp " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Xin chào {{contact_name}}"), 1).id();
        CampaignView campaign = campaignService.create(new CreateCampaign("Đợt " + uid(), templateId,
                new CampaignFilter(null, null, null, null, null, g, null), 3), 1);
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
        outboxService.processOutbox();
        scenarioCampaigns.add(campaign.id());
        return new Scenario(g, campaign, a, b, c);
    }

    @Test
    @DisplayName("Báo cáo: số liệu, tỷ lệ đúng mẫu số, lý do chưa nhận (bounce, lỗi), lý do bị loại và domain")
    void reportShowsWhoReceivedWhoNotAndWhy() {
        Scenario s = scenario();
        event("email.delivered", messageOf(s.campaign(), s.a()).getProviderId(), "");
        event("email.bounced", messageOf(s.campaign(), s.b()).getProviderId(),
                ",\"bounce\":{\"type\":\"Permanent\",\"subType\":\"NoEmail\",\"message\":\"Mailbox lan@xx.vn not found\"}");
        event("email.failed", messageOf(s.campaign(), s.c()).getProviderId(), ",\"failed\":{\"reason\":\"reached_daily_quota\"}");

        CampaignReport report = reportService.report(s.campaign().id());

        assertEquals(3, report.counts().total());
        assertEquals(7L, report.counts().matching(), "3 đủ điều kiện + 4 bị loại");
        assertEquals(4L, report.counts().excluded());
        assertEquals(2, report.counts().sent(), "a đã nhận và b bounce đã rời hệ thống; c lỗi nên chưa tính là gửi");
        assertEquals(1, report.counts().received());
        assertEquals(1, report.counts().bounced());
        assertEquals(1, report.counts().failed());
        assertEquals(0.5, report.rates().received(), 1e-9, "nhận / đã gửi");
        assertEquals(0.5, report.rates().bounced(), 1e-9, "bounce / đã gửi");
        assertEquals(0.0, report.rates().replied(), 1e-9, "chưa ai trả lời: 0 trên 1 thư đã nhận");

        Map<String, Long> notReceived = CrmCampaignReportService.asMap(report.notReceivedReasons());
        assertEquals(Map.of("MAILBOX_NOT_FOUND", 1L, "QUOTA_REACHED", 1L), notReceived);
        Map<String, Long> excluded = CrmCampaignReportService.asMap(report.excludedReasons());
        assertEquals(Map.of("UNSUBSCRIBED", 1L, "NO_CONSENT", 1L, "CONSENT_WITHDRAWN", 1L, "HARD_BOUNCED", 1L), excluded);

        assertEquals("example.com", report.domains().get(0).domain());
        assertEquals(3, report.domains().get(0).total());
        assertEquals(1, report.domains().get(0).received());
    }

    @Test
    @DisplayName("Lý do bounce lưu kèm chi tiết đã che email; thư trễ ghi delayed_at và vẫn là SENT; trả lời ghi replied_at")
    void eventsRecordTimestampsAndRedactedDetail() {
        Scenario s = scenario();
        CrmMessage mb = messageOf(s.campaign(), s.b());
        event("email.delivery_delayed", messageOf(s.campaign(), s.a()).getProviderId(), "");
        event("email.bounced", mb.getProviderId(),
                ",\"bounce\":{\"type\":\"Transient\",\"subType\":\"MailboxFull\",\"message\":\"Mailbox of lan@xx.vn is full\",\"diagnosticCode\":[\"smtp; 552 5.2.2 over quota\"]}");

        CrmMessage a = messageOf(s.campaign(), s.a());
        assertEquals(CrmMessageStatus.SENT, a.getStatus(), "trễ chưa phải kết quả cuối");
        assertNotNull(a.getDelayedAt());

        CrmMessage b = messageRepository.findById(mb.getId()).orElseThrow();
        assertEquals("MAILBOX_FULL", b.getReasonCode());
        assertEquals("MailboxFull", b.getBounceSubtype());
        assertNotNull(b.getBouncedAt());
        assertFalse(b.getProviderDetail().contains("lan@xx.vn"), b.getProviderDetail());
        assertTrue(b.getProviderDetail().contains("***@***"), b.getProviderDetail());
        assertTrue(b.getProviderDetail().contains("5.2.2"), "giữ mã SMTP để tra nguyên nhân");

        new TransactionTemplate(transactionManager).executeWithoutResult(t -> messageRepository.markReplied(a.getId(), LocalDateTime.now()));
        CampaignReport report = reportService.report(s.campaign().id());
        assertEquals(1, report.counts().replied());
        assertEquals(1, report.counts().delayed());
    }

    @Test
    @DisplayName("Danh sách người nhận: lọc theo trạng thái, lý do, domain, tên; EXCLUDED lấy từ bảng khách bị loại; email luôn che")
    void recipientListFilters() {
        Scenario s = scenario();
        event("email.bounced", messageOf(s.campaign(), s.b()).getProviderId(), ",\"bounce\":{\"type\":\"Permanent\",\"subType\":\"NoEmail\"}");
        event("email.failed", messageOf(s.campaign(), s.c()).getProviderId(), ",\"failed\":{\"reason\":\"reached_daily_quota\"}");
        Integer id = s.campaign().id();

        RecipientPage all = reportService.recipients(id, RecipientStatus.ALL, null, null, null, 0, 25);
        assertEquals(3, all.total());
        assertTrue(all.items().stream().allMatch(r -> r.emailMasked().contains("***")), "email đã che");

        RecipientPage notReceived = reportService.recipients(id, RecipientStatus.NOT_RECEIVED, null, null, null, 0, 25);
        assertEquals(Set.of(s.b().getId(), s.c().getId()), notReceived.items().stream().map(RecipientRow::contactId).collect(Collectors.toSet()));

        RecipientPage byReason = reportService.recipients(id, RecipientStatus.NOT_RECEIVED, "QUOTA_REACHED", null, null, 0, 25);
        assertEquals(1, byReason.total());
        assertEquals(s.c().getId(), byReason.items().get(0).contactId());

        assertEquals(3, reportService.recipients(id, RecipientStatus.ALL, null, "example.com", null, 0, 25).total());
        assertEquals(0, reportService.recipients(id, RecipientStatus.ALL, null, "gmail.com", null, 0, 25).total());
        assertEquals(1, reportService.recipients(id, RecipientStatus.ALL, null, null, "tt b", 0, 25).total(), "tìm theo tên trung tâm, không phân biệt hoa thường");

        RecipientPage excluded = reportService.recipients(id, RecipientStatus.EXCLUDED, null, null, null, 0, 25);
        assertEquals(4, excluded.total());
        assertTrue(excluded.items().stream().allMatch(r -> "EXCLUDED".equals(r.status()) && r.messageId() == null));
        assertEquals(1, reportService.recipients(id, RecipientStatus.EXCLUDED, "UNSUBSCRIBED", null, null, 0, 25).total());

        RecipientPage firstPage = reportService.recipients(id, RecipientStatus.ALL, null, null, null, 0, 2);
        assertEquals(2, firstPage.items().size());
        assertEquals(3, firstPage.total(), "tổng không phụ thuộc cỡ trang");
    }

    @Test
    @DisplayName("CSV: email đã che, ô bắt đầu bằng '=' bị vô hiệu hoá công thức, mỗi lần xuất ghi một dòng nhật ký CONTACTS_EXPORT")
    void csvIsMaskedSafeAndAudited() {
        String g = "g" + uid();
        contact(g, "=HYPERLINK(\"http://evil\",\"x\")");
        Integer templateId = templateService.create(new SaveTemplate("Csv " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Xin chào"), 1).id();
        CampaignView campaign = campaignService.create(new CreateCampaign("Đợt " + uid(), templateId,
                new CampaignFilter(null, null, null, null, null, g, null), 1), 1);
        long before = auditRepository.findAll().stream().filter(e -> CrmAuditService.CONTACTS_EXPORT.equals(e.getAction())
                && campaign.id().equals(e.getCampaignId())).count();

        String csv = reportService.exportCsv(campaign.id(), RecipientStatus.ALL, null, null, null, 1);

        assertTrue(csv.startsWith("﻿"), "BOM để Excel đọc đúng tiếng Việt");
        assertTrue(csv.contains("\"'=HYPERLINK("), csv);
        assertFalse(csv.contains(",=HYPERLINK"), "công thức không được đứng đầu ô");
        assertTrue(csv.contains("***@example.com"), csv);
        long after = auditRepository.findAll().stream().filter(e -> CrmAuditService.CONTACTS_EXPORT.equals(e.getAction())
                && campaign.id().equals(e.getCampaignId())).count();
        assertEquals(before + 1, after);
    }

    @Test
    @DisplayName("Tạo chiến dịch bị chặn khi có khách thiếu dữ liệu cho biến không có chữ dự phòng; không lưu gì")
    void campaignCreateRejectsRecipientsMissingVariable() {
        String g = "g" + uid();
        CrmContact withProvince = contact(g, "TT Có tỉnh " + uid());
        CrmContact noProvince = contact(g, "TT Thiếu tỉnh " + uid());
        sql("UPDATE crm_contacts SET province = NULL WHERE id = ?", noProvince.getId());
        Integer templateId = templateService.create(new SaveTemplate("Mv " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Tỉnh {{province}}"), 1).id();
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM crm_campaigns", Long.class);

        var ex = org.junit.jupiter.api.Assertions.assertThrows(com.moovpark.moovparkbackend.exceptions.BusinessException.class,
                () -> campaignService.create(new CreateCampaign("Đợt " + uid(), templateId,
                        new CampaignFilter(null, null, null, null, null, g, null), 2), 1));

        assertEquals("CRM_CAMPAIGN_MISSING_VARIABLES", ex.getErrorCode());
        assertTrue(ex.getMessage().contains("{{province}}: 1 khách"), ex.getMessage());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM crm_campaigns", Long.class), "transaction rollback, không còn chiến dịch");
        assertNotNull(withProvince);
    }

    @Test
    @DisplayName("Thư đã delivered rồi bounce trễ chỉ tính là bounce, không tính là đã nhận")
    void lateBounceIsNotCountedAsReceived() {
        Scenario s = scenario();
        String providerId = messageOf(s.campaign(), s.a()).getProviderId();
        event("email.delivered", providerId, "");
        event("email.bounced", providerId, ",\"bounce\":{\"type\":\"Permanent\",\"subType\":\"NoEmail\"}");
        CampaignReport report = reportService.report(s.campaign().id());

        assertEquals(0, report.counts().received(), "đã bounce thì không phải đã nhận");
        assertEquals(1, report.counts().bounced());
        RecipientPage received = reportService.recipients(s.campaign().id(), RecipientStatus.RECEIVED, null, null, null, 0, 25);
        assertEquals(0, received.total());
    }

    @Test
    @DisplayName("Chiến dịch cũ chưa có recipient_domain được điền lại khi mở báo cáo")
    void missingRecipientDomainIsBackfilledOnReport() {
        Scenario s = scenario();
        sql("UPDATE crm_messages SET recipient_domain = NULL WHERE campaign_id = ?", s.campaign().id());

        CampaignReport report = reportService.report(s.campaign().id());

        assertEquals("example.com", report.domains().get(0).domain());
        assertEquals(3, report.domains().get(0).total());
        assertEquals(3, reportService.recipients(s.campaign().id(), RecipientStatus.ALL, null, "example.com", null, 0, 25).total());
    }

    @Test
    @DisplayName("Lọc domain áp cả cho khách bị loại, và dòng bị loại có cột domain")
    void excludedListHonoursDomainFilter() {
        Scenario s = scenario();
        Integer id = s.campaign().id();

        RecipientPage hit = reportService.recipients(id, RecipientStatus.EXCLUDED, null, "example.com", null, 0, 25);
        assertEquals(4, hit.total());
        assertTrue(hit.items().stream().allMatch(r -> "example.com".equals(r.domain())));
        assertEquals(0, reportService.recipients(id, RecipientStatus.EXCLUDED, null, "gmail.com", null, 0, 25).total());
        assertTrue(reportService.toCsv(hit.items()).contains("\"example.com\""));
    }
}
