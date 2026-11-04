package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewTemplate;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SaveTemplate;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mẫu thư Q.4: lưu trường khung, chỉ nhận https, xem trước đúng khung, bộ mẫu khởi đầu idempotent. */
@SpringBootTest
@ActiveProfiles("test")
class CrmTemplateLayoutIT {

    @Autowired CrmTemplateService templateService;

    @Test
    void savesLayoutFieldsAndDefaultsByKind() {
        var campaign = templateService.create(new SaveTemplate("Q4 campaign", CrmTemplateKind.CAMPAIGN, "s", "Body",
                null, "vi", "grp-q4", "Pre", "https://moovpark.com/h.png", "Hero", "Go", "https://moovpark.com/go"), 1);
        var oneToOne = templateService.create(new SaveTemplate("Q4 letter", CrmTemplateKind.ONE_TO_ONE, "s", "Body"), 1);

        assertEquals(CrmTemplateLayout.NEWSLETTER, campaign.layout());
        assertEquals("vi", campaign.locale());
        assertEquals("grp-q4", campaign.groupKey());
        assertEquals("Go", campaign.ctaLabel());
        assertEquals(CrmTemplateLayout.LETTER, oneToOne.layout());
        assertNull(oneToOne.heroImageUrl());
    }

    @Test
    void rejectsNonHttpsHeroAndCtaUrls() {
        var badHero = new SaveTemplate("Bad hero", CrmTemplateKind.CAMPAIGN, "s", "b", null, null, null, null,
                "http://example.com/h.png", null, null, null);
        var badCta = new SaveTemplate("Bad cta", CrmTemplateKind.CAMPAIGN, "s", "b", null, null, null, null,
                null, null, "Go", "javascript:alert(1)");

        assertEquals("CRM_TEMPLATE_URL_INVALID", assertThrows(BusinessException.class, () -> templateService.create(badHero, 1)).getErrorCode());
        assertEquals("CRM_TEMPLATE_URL_INVALID", assertThrows(BusinessException.class, () -> templateService.create(badCta, 1)).getErrorCode());
    }

    @Test
    void previewUsesRequestedLayoutAndReportsMissingVariables() {
        var out = templateService.preview(new PreviewTemplate("Chào {{owner_name}}", "Nội dung", null,
                CrmTemplateLayout.NEWSLETTER, "vi", "Pre", null, null, "Go", "https://moovpark.com/go"), 1, CrmScope.global(1));

        assertTrue(out.html().contains("Pre"), "preheader của khung bản tin");
        assertTrue(out.html().contains("https://moovpark.com/go"));
        assertTrue(out.html().contains("https://moovpark.com/privacy-policy") || out.html().contains("Huỷ đăng ký"),
                "chân thư bản tin có link huỷ đăng ký");
        assertEquals("Chào", out.subject());
        assertEquals(java.util.List.of("owner_name"), out.missing());
    }

    @Test
    void starterPackIsIdempotent() {
        var first = templateService.installStarterPack(1);
        var second = templateService.installStarterPack(1);

        assertEquals(CrmStarterTemplates.ALL.size(), first.created() + first.skipped());
        assertEquals(0, second.created());
        assertEquals(CrmStarterTemplates.ALL.size(), second.skipped());
    }

    @Test
    void everyStarterTemplateRendersWithoutMissingVariables() {
        var renderer = new CrmTemplateRenderer();
        var contact = com.moovpark.moovparkbackend.models.CrmContact.builder().build();
        for (var s : CrmStarterTemplates.ALL) {
            var out = renderer.render(s.layout(), s.subject(), s.body(), s.preheader(), null, null, s.ctaLabel(), s.ctaUrl(),
                    s.locale(), contact, "https://example.com/u", null, new CrmTemplateRenderer.Context("Minh", "Hà"));
            assertEquals(java.util.List.of(), out.missing(), s.groupKey() + "/" + s.locale() + " có biến thiếu chữ dự phòng");
            assertTrue(out.html().length() < 100_000, s.groupKey() + " vượt 100 KB, Gmail sẽ cắt thư");
        }
    }

    @Test
    void oneToOnePreviewHasNoUnsubscribeFooterButCampaignPreviewHasIt() {
        var oneToOne = templateService.preview(new PreviewTemplate("s", "Nội dung", null, CrmTemplateLayout.LETTER, "vi",
                null, null, null, null, null, CrmTemplateKind.ONE_TO_ONE), 1, CrmScope.global(1));
        var campaign = templateService.preview(new PreviewTemplate("s", "Nội dung", null, CrmTemplateLayout.LETTER, "vi",
                null, null, null, null, null, CrmTemplateKind.CAMPAIGN), 1, CrmScope.global(1));

        assertFalse(oneToOne.html().contains("unsubscribe"), "thư 1-1 gửi thật không có chân huỷ đăng ký");
        assertTrue(campaign.html().contains("unsubscribe"));
    }
}
