package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrmTemplateRendererTest {

    private final CrmTemplateRenderer renderer = new CrmTemplateRenderer();

    private CrmContact contact(String center, String name) {
        return CrmContact.builder().centerName(center).contactName(name).build();
    }

    @Test
    void substitutesVariablesInSubjectAndBody() {
        var out = renderer.render("Chào {{center_name}}", "Xin chào **{{contact_name}}**",
                contact("Sao Mai", "Lan"), null);

        assertEquals("Chào Sao Mai", out.subject());
        assertTrue(out.html().contains("<strong>Lan</strong>"));
        assertTrue(out.text().contains("Lan"));
    }

    @Test
    void escapesHtmlInVariableValues() {
        var out = renderer.render("s", "Gửi {{center_name}}",
                contact("<script>alert(1)</script>", "x"), null);

        assertFalse(out.html().contains("<script>"));
        assertTrue(out.html().contains("&lt;script&gt;"));
    }

    @Test
    void rawHtmlAndScriptLinksInMarkdownAreNeutralised() {
        var out = renderer.render("s", "<img src=x onerror=alert(1)>\n\n[bấm](javascript:alert(1))",
                contact("a", "b"), null);

        assertFalse(out.html().contains("<img"));
        assertFalse(out.html().contains("javascript:"));
    }

    @Test
    void subjectCannotInjectHeaders() {
        var out = renderer.render("Hello\r\nBcc: evil@example.com", "x", contact("a", "b"), null);

        assertFalse(out.subject().contains("\n"));
        assertFalse(out.subject().contains("\r"));
    }

    @Test
    void campaignMailCarriesUnsubscribeLinkAndOneToOneDoesNot() {
        var campaign = renderer.render("s", "x", contact("a", "b"), "https://example.com/u?t=abc&x=1");
        var oneToOne = renderer.render("s", "x", contact("a", "b"), null);

        assertTrue(campaign.html().contains("Huỷ đăng ký"));
        assertTrue(campaign.html().contains("https://example.com/u?t=abc&amp;x=1"));
        assertFalse(oneToOne.html().contains("Huỷ đăng ký"));
    }

    @Test
    void missingVariableValuesBecomeEmpty() {
        var out = renderer.render("Chào {{contact_name}}!", "x", contact(null, null), null);

        assertEquals("Chào !", out.subject());
    }

    @Test
    void doubleQuoteInVariableCannotBreakOutOfLinkAttribute() {
        // Biến nằm trong URL của link markdown: dấu " trong tên trung tâm không được đóng thuộc tính href.
        var out = renderer.render("s", "[Xem](https://moovpark.com/c?n={{center_name}})",
                contact("x\" onmouseover=\"alert(1)", "b"), null);

        assertFalse(out.html().contains("\" onmouseover=\""), out.html());
        assertTrue(out.html().contains("&quot; onmouseover=&quot;"), out.html());
    }
}
