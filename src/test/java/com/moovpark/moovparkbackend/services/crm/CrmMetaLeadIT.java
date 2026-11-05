package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.config.CrmProperties;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.meta.MetaGraphClient;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmEmailKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactSpecs;
import com.moovpark.moovparkbackend.repositories.CrmEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmNotificationRepository;
import com.moovpark.moovparkbackend.repositories.CrmSequenceEnrollmentRepository;
import com.moovpark.moovparkbackend.services.social.MetaWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;

/**
 * Lead Ads page Moov → CRM, chạy trên DB thật + routing thật (scope bật, Phase L tắt). Graph được mock vì test không
 * gọi Meta thật.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.crm.scope-enabled=true",
        "app.crm.meta.enabled=true",
        "app.crm.meta.page-id=" + CrmMetaLeadIT.PAGE_ID,
        "app.crm.meta.page-token=" + CrmMetaLeadIT.PAGE_TOKEN
})
class CrmMetaLeadIT extends CrmScopeTestSupport {

    static final String PAGE_ID = "900000000000001";
    static final String PAGE_TOKEN = "EAA-test-crm-page-token";

    @MockBean MetaGraphClient meta;
    @Autowired CrmMetaLeadService metaLeadService;
    @Autowired CrmContactRepository contacts;
    @Autowired CrmEventRepository events;
    @Autowired CrmNotificationRepository notifications;
    @Autowired CrmSequenceEnrollmentRepository enrollments;
    @Autowired CrmProperties properties;
    @Autowired ObjectMapper objectMapper;
    @Autowired MetaWebhookService webhookService;
    @Autowired CrmGdprService gdprService;

    @BeforeEach
    void graphConfigured() {
        when(meta.isConfigured()).thenReturn(true);
    }

    private static String uid8() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String leadgen() {
        return "L" + uid8() + System.nanoTime() % 100000;
    }

    /** SĐT không trùng fixture của test khác: phone_hash dùng chung DB và có thể gộp nhầm nếu cố định. */
    private static String uniquePhone() {
        return "090" + String.format("%07d", Math.floorMod(System.nanoTime(), 10_000_000));
    }

    private JsonNode lead(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private CrmMetaLeadService.Outcome handle(String leadgenId, String json) {
        when(meta.fetchLead(eq(leadgenId), eq(PAGE_TOKEN))).thenReturn(lead(json));
        return metaLeadService.handle(PAGE_ID, leadgenId);
    }

    private CrmContact createContact(String email, String name, String phone, String country) {
        var detail = contactService.create(new CreateContact(email, "TT " + uid8(), name, phone, null, country, "test"));
        return contacts.findById(detail.id()).orElseThrow();
    }

    @Test
    @DisplayName("Lead mới: source META_LEAD, consent NOT_GIVEN, note form/campaign/custom, 1 contact + 1 thông báo khi retry")
    void newLeadIsStoredAndRetriedIdempotently() {
        User marketing = user("meta-mkt", UserRole.SYSTEM_MARKETING);
        String email = "meta-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Nguyễn Thị Lan"]},
                  {"name":"phone_number","values":["%s"]},
                  {"name":"email","values":["%s"]},
                  {"name":"chuong_trinh","values":["Piano cho bé"]}
                ],"form_id":"F-E1","campaign_name":"Moov Lead 2026","ad_id":"AD-9","platform":"fb"}
                """.formatted(uniquePhone(), email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(CrmSource.META_LEAD, c.getSource());
        assertEquals(CrmEmailKind.REAL, c.getEmailKind());
        assertEquals(CrmConsent.NOT_GIVEN, c.getMarketingConsent());
        assertEquals("Nguyễn Thị Lan", c.getContactName());
        assertEquals(properties.defaultCountry(), c.getCountry());
        assertFalse(c.canReceiveCampaign());
        assertNotNull(c.getSourceNote());
        assertTrue(c.getSourceNote().contains("F-E1"));
        assertTrue(c.getSourceNote().contains("Moov Lead 2026"));
        assertTrue(c.getSourceNote().contains("AD-9"));
        assertTrue(c.getSourceNote().contains("chuong_trinh: Piano cho bé"));
        assertTrue(contactService.detail(c.getId()).sourceNote().contains("F-E1"));
        assertTrue(events.existsBySvixId("meta-lead:" + leadgen));
        assertEquals(1, notifications.findByDedupeKey("meta-lead:" + leadgen + ":created:u" + marketing.getId()).size());

        assertEquals(CrmMetaLeadService.Outcome.DUPLICATE, metaLeadService.handle(PAGE_ID, leadgen));
        assertEquals(1, contacts.findByPhoneHash(c.getPhoneHash()).stream().filter(x -> x.getId().equals(c.getId())).count());
        assertEquals(1, notifications.findByDedupeKey("meta-lead:" + leadgen + ":created:u" + marketing.getId()).size());
        verify(meta, times(1)).fetchLead(leadgen, PAGE_TOKEN);

        var status = metaLeadService.status();
        assertTrue(status.configured());
        assertEquals(c.getId(), status.lastLeadContactId());
        assertTrue(status.leads24h() >= 1);
        assertNotEquals(PAGE_ID, status.pageIdMasked());
    }

    @Test
    @DisplayName("Email trùng: cập nhật chỗ trống, giữ source cũ, không tạo khách thứ hai")
    void duplicateEmailUpdatesExistingContactWithoutChangingSource() {
        String email = "meta-dup-" + uid8() + "@example.com";
        CrmContact existing = createContact(email, null, null, "VN");
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Tên Từ Meta"]},
                  {"name":"phone_number","values":["0987654321"]},
                  {"name":"email","values":["%s"]}
                ],"form_id":"F-DUP"}
                """.formatted(email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact updated = contacts.findByEmail(email).orElseThrow();
        assertEquals(existing.getId(), updated.getId());
        assertEquals(CrmSource.MANUAL, updated.getSource(), "upsert không được đổi nguồn khách cũ");
        assertEquals(CrmEmailKind.REAL, updated.getEmailKind());
        assertEquals("Tên Từ Meta", updated.getContactName());
        assertEquals("0987654321", updated.getPhone());
        assertEquals(updated.getId(), events.findByContactIdOrderByOccurredAtDesc(updated.getId()).get(0).getContactId());
    }

    @Test
    @DisplayName("Không email, SĐT khớp đúng 1 khách: điền tên vào khách đó, không tạo email giả")
    void phoneMatchSingleContactIsFilledInPlace() {
        String email = "meta-phone-one-" + uid8() + "@example.com";
        CrmContact existing = createContact(email, null, "0912345678", "VN");
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Lan Từ Meta"]},
                  {"name":"phone_number","values":["+84 912 345 678"]},
                  {"name":"province","values":["Hà Nội"]}
                ],"form_id":"F-P1"}
                """;

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact updated = contacts.findByEmail(email).orElseThrow();
        assertEquals(existing.getId(), updated.getId());
        assertEquals("Lan Từ Meta", updated.getContactName());
        assertEquals("Hà Nội", updated.getProvince());
        assertEquals("HA-NOI", updated.getSubdivisionCode());
        assertEquals(CrmEmailKind.REAL, updated.getEmailKind());
        assertEquals(CrmSource.MANUAL, updated.getSource());
        assertTrue(contacts.findByEmail("meta-" + leadgen + "@meta.invalid").isEmpty());
    }

    @Test
    @DisplayName("Không email, SĐT khớp nhiều khách: tạo khách mới email giả + thẻ rà trùng")
    void phoneMatchMultipleContactsCreatesPlaceholderWithReviewTag() {
        createContact("meta-phone-a-" + uid8() + "@example.com", "A", "0901111222", "VN");
        createContact("meta-phone-b-" + uid8() + "@example.com", "B", "0901111222", "VN");
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Khách Nghi Trùng"]},
                  {"name":"phone_number","values":["0901111222"]}
                ],"form_id":"F-P2"}
                """;

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact created = contacts.findByEmail("meta-" + leadgen + "@meta.invalid").orElseThrow();
        assertEquals(CrmSource.META_LEAD, created.getSource());
        assertEquals(CrmEmailKind.PLACEHOLDER, created.getEmailKind());
        assertEquals(CrmConsent.NOT_GIVEN, created.getMarketingConsent());
        assertTrue(contactService.detail(created.getId()).tags().contains(CrmMetaLeadService.PHONE_AMBIGUOUS_TAG));
    }

    @Test
    @DisplayName("Thiếu cả email lẫn SĐT: vẫn vào CRM bằng email giả, không vào chiến dịch/chuỗi")
    void missingEmailAndPhoneStillCreatesPlaceholderContact() {
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"tuoi_cua_con","values":["5"]}
                ],"form_id":"F-EMPTY"}
                """;

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact created = contacts.findByEmail("meta-" + leadgen + "@meta.invalid").orElseThrow();
        assertEquals(CrmSource.META_LEAD, created.getSource());
        assertEquals(CrmEmailKind.PLACEHOLDER, created.getEmailKind());
        assertEquals("Lead Meta", created.getContactName());
        assertEquals(CrmConsent.NOT_GIVEN, created.getMarketingConsent());
        assertFalse(created.canReceiveCampaign());
        assertFalse(CrmMessageService.hasDeliverableEmail(created), "email giả không được xếp thư 1-1/chuỗi");
        assertNotNull(created.getSourceNote());
        assertTrue(created.getSourceNote().contains("tuoi_cua_con: 5"));
        assertTrue(enrollments.findByContactIdInAndStatusIn(List.of(created.getId()),
                List.of(CrmSequenceEnrollmentStatus.ACTIVE, CrmSequenceEnrollmentStatus.PAUSED)).isEmpty());
    }

    @Test
    @DisplayName("Graph lỗi: rollback event (Meta retry được), status ghi lỗi đã lược token")
    void graphErrorIsRetriableAndRecordedWithoutToken() {
        String leadgen = leadgen();
        when(meta.fetchLead(eq(leadgen), eq(PAGE_TOKEN)))
                .thenThrow(new IllegalStateException("Meta API error token " + PAGE_TOKEN));

        assertThrows(IllegalStateException.class, () -> metaLeadService.handle(PAGE_ID, leadgen));

        assertFalse(events.existsBySvixId("meta-lead:" + leadgen), "lỗi phải rollback để retry xử lý lại");
        var status = metaLeadService.status();
        assertNotNull(status.lastError());
        assertFalse(status.lastError().contains(PAGE_TOKEN));
        assertNotNull(status.lastErrorAt());
    }

    @Test
    @DisplayName("Scope bật: lead có sales vùng thì gán owner + LEAD_ASSIGNED")
    void leadIsRoutedToSalesOfCountry() {
        User sales = user("meta-sales", UserRole.SYSTEM_SALES);
        territory(sales, "BV", UserRole.SYSTEM_SALES, false);
        String email = "meta-routed-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Khách Có Vùng"]},
                  {"name":"email","values":["%s"]},
                  {"name":"country","values":["BV"]}
                ],"form_id":"F-ROUTE"}
                """.formatted(email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(sales.getId(), c.getOwnerUserId());
        assertEquals("BV", c.getCountry());
        assertEquals(1, notifications.findByDedupeKey("meta-lead:" + leadgen + ":assigned").size());
        assertEquals(sales.getId(), notifications.findByDedupeKey("meta-lead:" + leadgen + ":assigned").get(0).getUserId());
    }

    @Test
    @DisplayName("Scope bật nhưng chưa có sales vùng: giữ chưa gán + LEAD_CREATED cho marketing")
    void unassignedLeadNotifiesMarketing() {
        User marketing = user("meta-mkt2", UserRole.SYSTEM_MARKETING);
        String email = "meta-queue-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Khách Chờ"]},
                  {"name":"email","values":["%s"]},
                  {"name":"country","values":["BV"]}
                ],"form_id":"F-QUEUE"}
                """.formatted(email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertNull(c.getOwnerUserId());
        assertEquals(1, notifications.findByDedupeKey("meta-lead:" + leadgen + ":created:u" + marketing.getId()).size());
        assertEquals("LEAD_CREATED", notifications.findByDedupeKey(
                "meta-lead:" + leadgen + ":created:u" + marketing.getId()).get(0).getType());
    }

    @Test
    @DisplayName("Province 121 ký tự bị cắt 120, lead vẫn lưu được")
    void longProvinceIsCappedBeforeDatabase() {
        String email = "meta-province-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String province = "x".repeat(121);
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Khách Tỉnh Dài"]},
                  {"name":"email","values":["%s"]},
                  {"name":"province","values":["%s"]}
                ],"form_id":"F-PROV"}
                """.formatted(email, province);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertEquals(120, c.getProvince().length());
        assertTrue(events.existsBySvixId("meta-lead:" + leadgen));
    }

    @Test
    @DisplayName("Câu hỏi form có khoá nhạy cảm bị redact khỏi source_note")
    void sensitiveCustomFieldIsRedacted() {
        String email = "meta-note-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"email","values":["%s"]},
                  {"name":"so_dien_thoai","values":["0909999888"]},
                  {"name":"chuong_trinh","values":["Piano cho bé"]}
                ],"form_id":"F-NOTE"}
                """.formatted(email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertFalse(c.getSourceNote().contains("0909999888"), c.getSourceNote());
        assertTrue(c.getSourceNote().contains("[đã ẩn]"), c.getSourceNote());
        assertTrue(c.getSourceNote().contains("Piano cho bé"), c.getSourceNote());
    }

    @Test
    @DisplayName("Email mới nhưng SĐT khớp đúng 1 khách: gộp vào khách cũ, không tạo email thứ hai")
    void newEmailWithKnownPhoneMergesIntoExistingContact() {
        String oldEmail = "meta-merge-old-" + uid8() + "@example.com";
        CrmContact existing = createContact(oldEmail, null, "0907777666", "VN");
        String newEmail = "meta-merge-new-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Tên Merge"]},
                  {"name":"email","values":["%s"]},
                  {"name":"phone_number","values":["0907777666"]}
                ],"form_id":"F-MERGE"}
                """.formatted(newEmail);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        assertTrue(contacts.findByEmail(newEmail).isEmpty(), "không tạo bản ghi email mới khi SĐT đã thuộc khách cũ");
        CrmContact updated = contacts.findByEmail(oldEmail).orElseThrow();
        assertEquals(existing.getId(), updated.getId());
        assertEquals("Tên Merge", updated.getContactName());
        assertEquals(existing.getId(), events.findByContactIdOrderByOccurredAtDesc(existing.getId()).get(0).getContactId());
    }

    @Test
    @DisplayName("Lead sau cung cấp email thật cho hồ sơ placeholder: nâng REAL, không tạo khách mới")
    void realEmailUpgradesPlaceholderContact() {
        String phone = uniquePhone();
        String firstLead = leadgen();
        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(firstLead, """
                {"field_data":[
                  {"name":"full_name","values":["Khách Chỉ SĐT"]},
                  {"name":"phone_number","values":["%s"]}
                ],"form_id":"F-UP1"}
                """.formatted(phone)));
        CrmContact placeholder = contacts.findByEmail("meta-" + firstLead + "@meta.invalid").orElseThrow();
        assertEquals(CrmEmailKind.PLACEHOLDER, placeholder.getEmailKind());

        String email = "meta-upgraded-" + uid8() + "@example.com";
        String secondLead = leadgen();
        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(secondLead, """
                {"field_data":[
                  {"name":"full_name","values":["Khách Đã Có Email"]},
                  {"name":"phone_number","values":["%s"]},
                  {"name":"email","values":["%s"]}
                ],"form_id":"F-UP2"}
                """.formatted(phone, email)));

        CrmContact upgraded = contacts.findByEmail(email).orElseThrow();
        assertEquals(placeholder.getId(), upgraded.getId());
        assertEquals(CrmEmailKind.REAL, upgraded.getEmailKind());
        assertTrue(contacts.findByEmail("meta-" + firstLead + "@meta.invalid").isEmpty());
        assertEquals(1L, jdbc.queryForObject("SELECT count(*) FROM crm_audit_events WHERE action = ? AND contact_id = ?",
                Long.class, "META_LEAD_EMAIL_UPGRADED", upgraded.getId()));
    }

    @Test
    @DisplayName("SĐT chỉ thuộc khách đã xoá: lead email mới bị bỏ qua, không hồi sinh")
    void erasedPhoneWithNewEmailIsIgnored() {
        String email = "erased-phone-" + uid8() + "@example.com";
        CrmContact erased = createContact(email, "Đã xoá", "0905555444", "VN");
        jdbc.update("UPDATE crm_contacts SET erased_at = now(), email = ?, phone = NULL WHERE id = ?",
                "erased-" + erased.getId() + "@erased.invalid", erased.getId());
        String leadgen = leadgen();
        String newEmail = "new-after-erase-" + uid8() + "@example.com";
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Người Mới"]},
                  {"name":"email","values":["%s"]},
                  {"name":"phone_number","values":["0905555444"]}
                ],"form_id":"F-ERASED"}
                """.formatted(newEmail);

        assertEquals(CrmMetaLeadService.Outcome.IGNORED, handle(leadgen, json));

        assertTrue(contacts.findByEmail(newEmail).isEmpty());
        assertTrue(events.existsBySvixId("meta-lead:" + leadgen));
        assertTrue(events.findByContactIdOrderByOccurredAtDesc(erased.getId()).isEmpty());
    }

    @Test
    @DisplayName("Placeholder bị chặn campaign spec và marketing không grant consent được")
    void placeholderCannotReceiveCampaignOrConsent() {
        User marketing = user("meta-mkt3", UserRole.SYSTEM_MARKETING);
        String leadgen = leadgen();
        String json = """
                {"field_data":[{"name":"full_name","values":["Chỉ Có Tên"]}],"form_id":"F-PH"}
                """;

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));
        CrmContact c = contacts.findByEmail("meta-" + leadgen + "@meta.invalid").orElseThrow();

        assertTrue(c.isBlockedFromCampaigns());
        assertTrue(contacts.findAll(CrmContactSpecs.blockedFromCampaigns()).stream()
                .anyMatch(x -> x.getId().equals(c.getId())));
        BusinessException ex = assertThrows(BusinessException.class, () -> contactService.changeConsent(c.getId(),
                new ChangeConsent(CrmConsent.GRANTED, "Khách đồng ý qua điện thoại ngày 05/11"), marketing.getId(), true));
        assertEquals("CRM_CONSENT_PLACEHOLDER", ex.getErrorCode());
    }

    @Test
    @DisplayName("Webhook lỗi trả failed để Meta retry; replay tạo đúng 1 khách")
    void webhookFailureReturnsRetryThenReplayCreatesOneContact() {
        String email = "meta-replay-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"full_name","values":["Khách Replay"]},
                  {"name":"email","values":["%s"]}
                ],"form_id":"F-REPLAY"}
                """.formatted(email);
        when(meta.verifySignature(anyString(), anyString())).thenReturn(true);
        when(meta.fetchLead(eq(leadgen), eq(PAGE_TOKEN)))
                .thenThrow(new IllegalStateException("Meta API down"))
                .thenReturn(lead(json));
        String body = """
                {"entry":[{"id":"%s","changes":[{"field":"leadgen","value":{"leadgen_id":"%s"}}]}]}
                """.formatted(PAGE_ID, leadgen);

        MetaWebhookService.Result failed = webhookService.handleEventResult(body, "sha256=x");
        assertTrue(failed.signatureValid());
        assertEquals(1, failed.failedLeads());
        assertFalse(events.existsBySvixId("meta-lead:" + leadgen));

        MetaWebhookService.Result retried = webhookService.handleEventResult(body, "sha256=x");
        assertEquals(0, retried.failedLeads());
        assertNotNull(contacts.findByEmail(email).orElse(null));

        MetaWebhookService.Result replay = webhookService.handleEventResult(body, "sha256=x");
        assertEquals(0, replay.failedLeads());
        CrmContact created = contacts.findByEmail(email).orElseThrow();
        assertEquals(1, events.findByContactIdOrderByOccurredAtDesc(created.getId()).size());
    }

    @Test
    @DisplayName("Lỗi Graph cũ vẫn giữ lastError; lead thành công cập nhật lastSuccessAt")
    void successfulLeadKeepsLastErrorButRecordsSuccess() {
        String badLeadgen = leadgen();
        when(meta.fetchLead(eq(badLeadgen), eq(PAGE_TOKEN))).thenThrow(new IllegalStateException("Meta API error"));
        assertThrows(IllegalStateException.class, () -> metaLeadService.handle(PAGE_ID, badLeadgen));
        String error = metaLeadService.status().lastError();
        assertNotNull(error);

        String email = "meta-clear-" + uid8() + "@example.com";
        String goodLeadgen = leadgen();
        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(goodLeadgen, """
                {"field_data":[
                  {"name":"full_name","values":["Khách Sau Lỗi"]},
                  {"name":"email","values":["%s"]}
                ],"form_id":"F-CLEAR"}
                """.formatted(email)));

        var status = metaLeadService.status();
        assertEquals(error, status.lastError(), "giữ lỗi cũ để admin biết đã từng lỗi");
        assertNotNull(status.lastSuccessAt());
    }

    @Test
    @DisplayName("Key tiếng Việt có dấu: Số điện thoại/Họ tên/Ngày sinh/Địa chỉ bị redact")
    void vietnameseSensitiveKeysAreRedacted() {
        String email = "meta-vn-note-" + uid8() + "@example.com";
        String leadgen = leadgen();
        String json = """
                {"field_data":[
                  {"name":"email","values":["%s"]},
                  {"name":"Số điện thoại","values":["0908888777"]},
                  {"name":"Họ tên","values":["Nguyễn Văn Bí"]},
                  {"name":"Ngày sinh","values":["01/01/1990"]},
                  {"name":"Địa chỉ","values":["12 Lê Lợi"]},
                  {"name":"Chương trình","values":["Piano cho bé"]}
                ],"form_id":"F-VN"}
                """.formatted(email);

        assertEquals(CrmMetaLeadService.Outcome.APPLIED, handle(leadgen, json));

        CrmContact c = contacts.findByEmail(email).orElseThrow();
        assertFalse(c.getSourceNote().contains("0908888777"), c.getSourceNote());
        assertFalse(c.getSourceNote().contains("Nguyễn Văn Bí"), c.getSourceNote());
        assertFalse(c.getSourceNote().contains("01/01/1990"), c.getSourceNote());
        assertFalse(c.getSourceNote().contains("12 Lê Lợi"), c.getSourceNote());
        assertTrue(c.getSourceNote().contains("Chương trình: Piano cho bé"), c.getSourceNote());
        assertTrue(c.getSourceNote().contains("[đã ẩn]"), c.getSourceNote());
    }
}
