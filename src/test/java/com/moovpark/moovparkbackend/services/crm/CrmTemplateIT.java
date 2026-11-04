package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.models.CrmCampaign;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmMessage;
import com.moovpark.moovparkbackend.models.enums.CrmCampaignStatus;
import com.moovpark.moovparkbackend.models.enums.CrmConsent;
import com.moovpark.moovparkbackend.models.enums.CrmMessageDirection;
import com.moovpark.moovparkbackend.models.enums.CrmMessageStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmCampaignRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmMessageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Phase 5: lọc mẫu, metadata biến, thống kê dùng mẫu và nhân bản. */
@SpringBootTest
@ActiveProfiles("test")
class CrmTemplateIT {

    @Autowired CrmTemplateService templateService;
    @Autowired CrmCampaignRepository campaignRepository;
    @Autowired CrmContactRepository contactRepository;
    @Autowired CrmMessageRepository messageRepository;
    @Autowired CrmAuditEventRepository auditRepository;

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

    private CrmContact contact() {
        return contactRepository.save(CrmContact.builder()
                .email("tpl-" + uid() + "@example.com")
                .centerName("TT " + uid())
                .contactName("Lan")
                .province("Hà Nội")
                .country("VN")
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
