package com.moovpark.moovparkbackend.services.crm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CampaignFilter;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.integration.resend.MailGateway;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Đồng ý nhận thư marketing và sửa thông tin khách kiểu merge patch, trên Postgres thật. */
@SpringBootTest
@ActiveProfiles("test")
class CrmConsentIT {

    private static final String TAG = CrmInquiryService.NO_NEWSLETTER_TAG;
    private static final ChangeConsent GRANT = new ChangeConsent(CrmConsent.GRANTED, "Khách đồng ý qua điện thoại ngày 28/10");

    @Autowired CrmContactService contactService;
    @Autowired CrmInquiryService inquiryService;
    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignService campaignService;
    @Autowired CrmOutboxService outboxService;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;
    @Autowired ObjectMapper objectMapper;

    @MockBean MailGateway mailGateway;

    private static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private CrmContact manual() {
        var d = contactService.create(new CreateContact("cs-" + uid() + "@example.com", "TT " + uid(), "Lan", "0901234567",
                "Hà Nội", "VN", "Khách đưa danh thiếp tại hội chợ"));
        return contactRepository.findById(d.id()).orElseThrow();
    }

    /** Khách chưa đồng ý: vào CRM qua form liên hệ trên website. */
    private CrmContact fromWebForm() {
        String email = "web-" + uid() + "@example.com";
        inquiryService.recordWebInquiry("Chị Mai", email, "VN", "TT Web", "Hỏi giá", "Cho em hỏi giá");
        return contactRepository.findByEmail(email).orElseThrow();
    }

    /** Tag nạp lazy nên đọc qua detail() (có transaction), không qua entity đã tách khỏi session. */
    private Set<String> tagsOf(CrmContact c) {
        return contactService.detail(c.getId()).tags();
    }

    private CrmContact reload(CrmContact c) {
        return contactRepository.findById(c.getId()).orElseThrow();
    }

    private void patch(CrmContact c, String json) throws Exception {
        contactService.patch(c.getId(), objectMapper.readTree(json));
    }

    @Test
    @DisplayName("Khách nhập tay có căn cứ là GRANTED (giữ hành vi cũ); khách từ form liên hệ là NOT_GIVEN kèm tag phản chiếu")
    void initialConsentFollowsSource() {
        CrmContact manual = manual();
        assertEquals(CrmConsent.GRANTED, manual.getMarketingConsent());
        assertEquals("Khách đưa danh thiếp tại hội chợ", manual.getConsentBasis());
        assertNotNull(manual.getConsentAt());
        assertFalse(tagsOf(manual).contains(TAG));

        CrmContact web = fromWebForm();
        assertEquals(CrmConsent.NOT_GIVEN, web.getMarketingConsent());
        assertNull(web.getConsentBasis());
        assertTrue(tagsOf(web).contains(TAG), "tag phản chiếu để bản app cũ còn đọc được khi rollback");
    }

    @Test
    @DisplayName("Chiến dịch chỉ nhận khách GRANTED; ghi GRANTED rồi khách mới vào danh sách, rút lại thì ra, kể cả thư đã xếp hàng")
    void campaignFollowsConsent() {
        when(mailGateway.send(any())).thenAnswer(inv -> new MailGateway.SendResult("re_" + UUID.randomUUID()));
        String group = "g" + uid();
        CrmContact web = fromWebForm();
        contactService.setTags(web.getId(), Set.of(group, TAG)); // giữ nguyên tag đồng ý, chỉ thêm nhóm
        Integer templateId = templateService.create(new SaveTemplate("Consent " + uid(), CrmTemplateKind.CAMPAIGN,
                "Chiến dịch " + uid(), "Xin chào {{contact_name}}"), 1).id();
        CampaignFilter filter = new CampaignFilter(null, null, null, null, null, group, null);

        var before = campaignService.preview(new PreviewCampaign(templateId, filter));
        assertEquals(1, before.matching());
        assertEquals(0, before.eligible());
        assertEquals(1, before.noConsent());

        contactService.changeConsent(web.getId(), GRANT, 1, true);
        assertEquals(1, campaignService.preview(new PreviewCampaign(templateId, filter)).eligible());
        assertFalse(tagsOf(web).contains(TAG), "GRANTED gỡ tag phản chiếu");

        var campaign = campaignService.create(new CreateCampaign("Đợt đồng ý", templateId, filter, 1), 1);
        contactService.changeConsent(web.getId(), new ChangeConsent(CrmConsent.WITHDRAWN, null), 1, false);
        outboxService.processOutbox();

        CrmMessage m = messageRepository.findByCampaignId(campaign.id()).get(0);
        assertEquals(CrmMessageStatus.FAILED, m.getStatus(), "rút đồng ý sau khi xếp hàng thì không gửi");
        assertEquals("SUPPRESSED", m.getFailureCode());
        verify(mailGateway, never()).send(argThat(mail -> ("crm-msg-" + m.getId()).equals(mail.idempotencyKey())));
    }

    @Test
    @DisplayName("Ghi GRANTED: chỉ marketing/admin, bắt buộc căn cứ, và không được với khách đã huỷ/bounce; mọi thay đổi vào nhật ký")
    void grantRules() {
        CrmContact c = fromWebForm();

        assertThrows(ForbiddenException.class, () -> contactService.changeConsent(c.getId(), GRANTED_WITH_BASIS(), 1, false));
        assertEquals("CRM_CONSENT_BASIS_REQUIRED", assertThrows(BusinessException.class,
                () -> contactService.changeConsent(c.getId(), new ChangeConsent(CrmConsent.GRANTED, " ngắn "), 1, true)).getErrorCode());
        assertEquals(CrmConsent.NOT_GIVEN, reload(c).getMarketingConsent());

        contactService.changeConsent(c.getId(), GRANT, 1, true);
        CrmContact granted = reload(c);
        assertEquals(CrmConsent.GRANTED, granted.getMarketingConsent());
        assertEquals("Khách đồng ý qua điện thoại ngày 28/10", granted.getConsentBasis());
        assertEquals(1, granted.getConsentByUserId());
        var event = auditRepository.findAll().stream()
                .filter(e -> CrmAuditService.CONSENT_CHANGE.equals(e.getAction()) && c.getId().equals(e.getContactId())).findFirst().orElseThrow();
        assertTrue(event.getDetail().contains("NOT_GIVEN") && event.getDetail().contains("GRANTED"), event.getDetail());

        granted.setBouncedAt(LocalDateTime.now());
        contactRepository.save(granted);
        assertEquals("CRM_CONSENT_BLOCKED", assertThrows(BusinessException.class,
                () -> contactService.changeConsent(c.getId(), GRANT, 1, true)).getErrorCode());
        // Rút lại đồng ý (hướng an toàn) thì sales cũng làm được.
        contactService.changeConsent(c.getId(), new ChangeConsent(CrmConsent.WITHDRAWN, "Khách gọi điện xin dừng"), 1, false);
        assertEquals(CrmConsent.WITHDRAWN, reload(c).getMarketingConsent());
    }

    private static ChangeConsent GRANTED_WITH_BASIS() {
        return GRANT;
    }

    @Test
    @DisplayName("Tag đồng ý do hệ thống giữ: thêm/gỡ tay qua setTags hay bulkTags đều 400 CRM_TAG_RESERVED; giữ nguyên thì qua")
    void consentTagIsReserved() {
        CrmContact web = fromWebForm(); // có tag
        CrmContact manual = manual();    // không có tag

        assertEquals("CRM_TAG_RESERVED", assertThrows(BusinessException.class,
                () -> contactService.setTags(web.getId(), Set.of("vip"))).getErrorCode(), "gỡ tag đồng ý");
        assertEquals("CRM_TAG_RESERVED", assertThrows(BusinessException.class,
                () -> contactService.setTags(manual.getId(), Set.of("vip", TAG))).getErrorCode(), "thêm tag đồng ý");
        assertEquals("CRM_TAG_RESERVED", assertThrows(BusinessException.class,
                () -> contactService.bulkTags(List.of(manual.getId()), Set.of(TAG), Set.of())).getErrorCode());
        assertEquals("CRM_TAG_RESERVED", assertThrows(BusinessException.class,
                () -> contactService.bulkTags(List.of(web.getId()), Set.of(), Set.of(TAG))).getErrorCode());

        contactService.setTags(web.getId(), Set.of("vip", TAG)); // giữ nguyên tag đồng ý, thêm tag khác: được
        assertTrue(tagsOf(web).containsAll(Set.of("vip", TAG)));
        assertEquals(1, contactService.bulkTags(List.of(web.getId()), Set.of("khac"), Set.of("vip")));
    }

    @Test
    @DisplayName("Huỷ đăng ký đặt đồng ý thành WITHDRAWN")
    void unsubscribeWithdrawsConsent() {
        CrmContact c = manual();
        contactService.changeConsent(c.getId(), GRANT, 1, true); // người ghi đồng ý là user 1
        assertEquals(1, reload(c).getConsentByUserId());

        contactService.unsubscribe(c.getId());

        CrmContact after = reload(c);
        assertEquals(CrmConsent.WITHDRAWN, after.getMarketingConsent());
        assertNotNull(after.getUnsubscribedAt());
        assertNull(after.getConsentByUserId(), "khách tự huỷ thì không được ghi là do người ghi đồng ý trước đó làm");
    }

    @Test
    @DisplayName("PATCH merge: trường vắng giữ nguyên, null xoá; đặt được expectedValue và nextFollowUpAt")
    void patchIsAMergePatch() throws Exception {
        CrmContact c = manual();
        String center = reload(c).getCenterName();

        patch(c, "{\"phone\":null,\"province\":\"Đà Nẵng\",\"expectedValue\":15000000.5,\"nextFollowUpAt\":\"2026-11-05T09:30:00\"}");

        CrmContact after = reload(c);
        assertEquals(center, after.getCenterName(), "trường vắng được giữ nguyên");
        assertEquals("Lan", after.getContactName());
        assertNull(after.getPhone(), "null xoá");
        assertEquals("Đà Nẵng", after.getProvince());
        assertEquals(new BigDecimal("15000000.50"), after.getExpectedValue());
        assertEquals(LocalDateTime.of(2026, 11, 5, 9, 30), after.getNextFollowUpAt());

        patch(c, "{\"expectedValue\":null,\"nextFollowUpAt\":null,\"province\":\"  \"}");
        CrmContact cleared = reload(c);
        assertEquals(0, cleared.getExpectedValue().signum());
        assertNull(cleared.getNextFollowUpAt());
        assertNull(cleared.getProvince(), "chuỗi trắng coi như xoá");
    }

    @Test
    @DisplayName("PATCH: trường lạ hoặc sai kiểu bị từ chối và KHÔNG sửa gì (kể cả các trường hợp lệ đi kèm)")
    void patchRejectsBadFieldsAtomically() throws Exception {
        CrmContact c = manual();
        String province = reload(c).getProvince();

        assertEquals("CRM_PATCH_UNKNOWN_FIELD", assertThrows(BusinessException.class,
                () -> patch(c, "{\"province\":\"Huế\",\"stage\":\"WON\"}")).getErrorCode());
        assertEquals("CRM_PATCH_UNKNOWN_FIELD", assertThrows(BusinessException.class,
                () -> patch(c, "{\"email\":\"khac@example.com\"}")).getErrorCode());
        for (String bad : new String[]{"{\"province\":5}", "{\"expectedValue\":\"abc\"}", "{\"expectedValue\":-1}",
                "{\"nextFollowUpAt\":\"mai\"}", "{\"phone\":\"" + "9".repeat(41) + "\"}", "[]", "\"x\""}) {
            assertEquals("CRM_PATCH_INVALID", assertThrows(BusinessException.class, () -> patch(c, bad)).getErrorCode(), bad);
        }
        assertEquals(province, reload(c).getProvince());
    }
}
