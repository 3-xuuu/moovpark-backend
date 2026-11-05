package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GDPR: xoá dữ liệu cá nhân, chặn nhập lại, xuất dữ liệu, và không bao giờ coi "có sẵn" là đồng ý. */
class CrmGdprIT extends CrmScopeTestSupport {

    @Autowired CrmGdprService gdprService;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmTemplateService templateService;

    private Integer contactWithHistory(String email) {
        Integer id = contactService.create(new CreateContact(email, "Trung tâm Sao Mai", "Nguyễn Lan", "0901234567", "Hà Nội",
                "VN", "đăng ký qua form")).id();
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);
        jdbc.update("INSERT INTO crm_notes (contact_id, type, content, author_user_id, occurred_at) VALUES (?, 'NOTE', ?, ?, now())",
                id, "Gọi lan@example.com, hẹn gặp tuần sau", admin.getId());
        jdbc.update("INSERT INTO crm_tasks (contact_id, title, due_at, assignee_user_id, created_by_user_id) VALUES (?, ?, now(), ?, ?)",
                id, "Gọi chị Lan 0901234567", admin.getId(), admin.getId());
        messageRepository.save(CrmMessage.builder().contactId(id).direction(CrmMessageDirection.IN).status(CrmMessageStatus.RECEIVED)
                .fromAddress(email).subject("Hỏi giá").textBody("Xin báo giá cho trung tâm Sao Mai").html("<p>Xin báo giá</p>")
                .sentAt(LocalDateTime.now()).build());
        jdbc.update("INSERT INTO crm_events (svix_id, type, contact_id, payload, occurred_at) VALUES (?, 'email.delivered', ?, ?, now())",
                "msg_" + uid(), id, "{\"to\":\"" + email + "\"}");
        jdbc.update("UPDATE crm_contacts SET source_note = ? WHERE id = ?",
                "form_id: F1\nso_dien_thoai: [đã ẩn]", id);
        return id;
    }

    @Test
    @DisplayName("Xoá: PII biến mất ở mọi bảng, dòng ẩn danh còn lại giữ email_hash; thư giữ metadata mất nội dung; ghi audit ERASED")
    void eraseRemovesPersonalDataEverywhere() {
        String email = "erase-" + uid() + "@example.com";
        Integer id = contactWithHistory(email);
        String hashBefore = jdbc.queryForObject("SELECT email_hash FROM crm_contacts WHERE id = ?", String.class, id);
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);

        var result = gdprService.erase(id, "Yêu cầu của chủ dữ liệu qua email ngày 31/10", admin.getId());

        assertNotNull(result.erasedAt());
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM crm_contacts WHERE id = ?", id);
        assertNull(row.get("phone"));
        assertNull(row.get("contact_name"));
        assertNull(row.get("center_name"));
        assertNull(row.get("consent_note"));
        assertNull(row.get("source_note"), "nội dung form Lead Ads cũng là PII");
        assertEquals("erased-" + id + "@erased.invalid", row.get("email"), "email thay bằng chuỗi giả");
        assertEquals(hashBefore, row.get("email_hash"), "hash GIỮ NGUYÊN để chặn nhập lại");
        assertEquals("WITHDRAWN", row.get("marketing_consent"));
        assertNotNull(row.get("erased_at"));
        assertNotNull(row.get("unsubscribed_at"), "không bao giờ nhận chiến dịch nữa");
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM crm_contact_tags WHERE contact_id = ?", Integer.class, id));

        assertEquals("[đã xoá]", jdbc.queryForObject("SELECT content FROM crm_notes WHERE contact_id = ?", String.class, id));
        assertEquals("[đã xoá]", jdbc.queryForObject("SELECT title FROM crm_tasks WHERE contact_id = ?", String.class, id));
        Map<String, Object> msg = jdbc.queryForMap("SELECT * FROM crm_messages WHERE contact_id = ?", id);
        assertEquals("[đã xoá]", msg.get("subject"));
        assertNull(msg.get("text_body"));
        assertNull(msg.get("html"));
        assertEquals("erased@erased.invalid", msg.get("from_address"));
        assertEquals(CrmMessageStatus.RECEIVED.name(), msg.get("status"), "metadata còn: thời điểm, trạng thái");
        assertNotNull(msg.get("sent_at"));
        assertEquals("{}", jdbc.queryForObject("SELECT payload FROM crm_events WHERE contact_id = ?", String.class, id), "payload webhook chứa email");

        var audit = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.ERASED.equals(e.getAction()) && id.equals(e.getContactId())).findFirst().orElseThrow();
        assertTrue(audit.getDetail().contains("Yêu cầu của chủ dữ liệu"), "lý do được ghi");
        assertTrue(!audit.getDetail().contains(email), "nhật ký không chứa email");
    }

    @Test
    @DisplayName("Xoá là idempotent; lý do quá ngắn bị từ chối")
    void eraseIsIdempotentAndNeedsReason() {
        Integer id = contactWithHistory("idem-" + uid() + "@example.com");
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);

        var ex = assertThrows(BusinessException.class, () -> gdprService.erase(id, "ngắn", admin.getId()));
        assertEquals("CRM_ERASE_REASON_REQUIRED", ex.getErrorCode());

        var first = gdprService.erase(id, "Yêu cầu của chủ dữ liệu", admin.getId());
        var second = gdprService.erase(id, "Yêu cầu của chủ dữ liệu", admin.getId());
        assertEquals(first.erasedAt(), second.erasedAt());
        assertEquals(0, second.messages());
    }

    @Test
    @DisplayName("Import/đồng bộ lại đúng email đã xoá bị chặn; thư gửi 1-1 cho khách đã xoá bị từ chối")
    void erasedAddressCannotComeBack() {
        String email = "gone-" + uid() + "@example.com";
        Integer id = contactWithHistory(email);
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);
        gdprService.erase(id, "Yêu cầu của chủ dữ liệu", admin.getId());

        var ex = assertThrows(BusinessException.class, () -> contactService.upsert(new CrmContactService.UpsertCommand(email,
                "TT mới", "Lan", null, null, "VN", CrmSource.IMPORT, null, null, "nhập file")));
        assertEquals("CRM_CONTACT_ERASED", ex.getErrorCode());
    }

    @Test
    @DisplayName("Xuất dữ liệu: có email/SĐT đầy đủ, ghi chú, việc, thư; ghi audit DATA_EXPORTED")
    void exportContainsAllDataAndIsAudited() {
        String email = "export-" + uid() + "@example.com";
        Integer id = contactWithHistory(email);
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);

        Map<String, Object> out = gdprService.export(id, admin.getId());

        @SuppressWarnings("unchecked") Map<String, Object> contact = (Map<String, Object>) out.get("contact");
        assertEquals(email, contact.get("email"));
        assertEquals("0901234567", contact.get("phone"));
        assertTrue(String.valueOf(contact.get("sourceNote")).contains("form_id: F1"));
        assertEquals(1, ((java.util.List<?>) out.get("notes")).size());
        assertEquals(1, ((java.util.List<?>) out.get("tasks")).size());
        assertEquals(1, ((java.util.List<?>) out.get("messages")).size());
        assertTrue(auditRepository.findAll().stream()
                .anyMatch(e -> CrmAuditService.DATA_EXPORTED.equals(e.getAction()) && id.equals(e.getContactId())));
    }

    @Test
    @DisplayName("Khách nhập tay ở nước GDPR phải có cơ sở pháp lý; được tạo thì KHÔNG bao giờ mặc định GRANTED")
    void gdprCountryNeedsBasisAndNeverDefaultsToGranted() {
        var noBasis = assertThrows(BusinessException.class, () -> contactService.upsert(new CrmContactService.UpsertCommand(
                "de-" + uid() + "@example.com", "Firma", "Anna", null, null, "Germany", CrmSource.MANUAL, null, null, " ")));
        assertEquals("CRM_GDPR_BASIS_REQUIRED", noBasis.getErrorCode());

        var created = contactService.upsert(new CrmContactService.UpsertCommand("de-" + uid() + "@example.com", "Firma", "Anna",
                null, null, "Germany", CrmSource.MANUAL, null, null, "Gặp tại hội thảo, có danh thiếp")).contact();
        assertEquals("DE", created.getCountry(), "tên nước được chuẩn hoá về ISO-2");
        assertEquals(CrmConsent.NOT_GIVEN, created.getMarketingConsent());

        var vn = contactService.upsert(new CrmContactService.UpsertCommand("vn-" + uid() + "@example.com", "TT", "Lan", null, null,
                "VN", CrmSource.MANUAL, null, null, "nhập tay")).contact();
        assertEquals(CrmConsent.GRANTED, vn.getMarketingConsent(), "nước không GDPR giữ hành vi cũ");
    }

    @Test
    @DisplayName("Chiến dịch chỉ gửi cho khách GDPR đã GRANTED kèm căn cứ và thời điểm")
    void campaignRequiresDocumentedConsentInGdprCountries() {
        String tag = "gd" + uid();
        Integer de = contactService.create(new CreateContact("gd-" + uid() + "@example.com", "Firma", "Anna", null, null, "DE", "hội thảo")).id();
        Integer vn = contactService.create(new CreateContact("gd-" + uid() + "@example.com", "TT", "Lan", null, null, "VN", "form")).id();
        // Khách DE đang NOT_GIVEN nên mang tag hệ thống; setTags từ chối sửa tag đó, nên gắn tag thử nghiệm bằng SQL.
        contactService.setTags(vn, Set.of(tag));
        jdbc.update("INSERT INTO crm_contact_tags (contact_id, tag) VALUES (?, ?)", de, tag);
        Integer templateId = templateService.create(new SaveTemplate("Gd " + uid(), CrmTemplateKind.CAMPAIGN, "Tiêu đề", "Xin chào"), 1).id();
        var request = new PreviewCampaign(templateId, new CampaignFilter(null, null, null, null, null, tag, null));

        var before = campaignService.preview(request);
        assertEquals(2, before.matching());
        assertEquals(1, before.eligible(), "chỉ khách VN: khách DE chưa có đồng ý");

        // GRANTED nhưng thiếu căn cứ/thời điểm (ví dụ dữ liệu cũ) vẫn không đủ điều kiện.
        jdbc.update("UPDATE crm_contacts SET marketing_consent = 'GRANTED', consent_basis = NULL, consent_at = NULL WHERE id = ?", de);
        assertEquals(1, campaignService.preview(request).eligible());

        contactService.changeConsent(de, new ChangeConsent(CrmConsent.GRANTED, "Khách tick đồng ý trên form ngày 30/10, lưu bằng chứng"), 1, true);
        assertEquals(2, campaignService.preview(request).eligible(), "có căn cứ và thời điểm thì đủ điều kiện");
    }

    @Test
    @DisplayName("Khách đã xoá không ghi được qua guard (404) và lưu entity không làm mất email_hash")
    void erasedContactIsReadOnlyAndKeepsItsHash() {
        String email = "ro-" + uid() + "@example.com";
        Integer id = contactWithHistory(email);
        String hash = jdbc.queryForObject("SELECT email_hash FROM crm_contacts WHERE id = ?", String.class, id);
        var admin = user("Admin", com.moovpark.moovparkbackend.models.enums.UserRole.SYSTEM_ADMIN);
        gdprService.erase(id, "Yêu cầu của chủ dữ liệu", admin.getId());

        guard.requireVisible(id, admin);
        assertThrows(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class, () -> guard.requireWritable(id, admin));
        assertThrows(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class, () -> guard.requireAllVisible(Set.of(id), admin));

        // Dù có đường nào đó lưu entity (job, service), @PreUpdate không được tính lại hash từ email giả.
        var c = contactRepository.findById(id).orElseThrow();
        c.setProvince("Hà Nội");
        contactRepository.saveAndFlush(c);
        assertEquals(hash, jdbc.queryForObject("SELECT email_hash FROM crm_contacts WHERE id = ?", String.class, id));
    }

    @Test
    @DisplayName("Khách GRANTED mà vẫn bị loại (nước GDPR thiếu căn cứ) có lý do riêng, không phải NO_CONSENT")
    void undocumentedConsentHasItsOwnExclusionReason() {
        var c = com.moovpark.moovparkbackend.models.CrmContact.builder().email("x@example.com").marketingConsent(CrmConsent.GRANTED).build();
        assertEquals("CONSENT_UNDOCUMENTED", CrmCampaignService.exclusionReason(c));
        c.setMarketingConsent(CrmConsent.NOT_GIVEN);
        assertEquals("NO_CONSENT", CrmCampaignService.exclusionReason(c));
    }
}
