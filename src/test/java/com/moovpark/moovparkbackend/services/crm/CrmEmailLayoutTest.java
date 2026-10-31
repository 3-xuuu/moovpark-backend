package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Khung thư LETTER / NEWSLETTER, biến có chữ dự phòng và danh sách biến thiếu. */
class CrmEmailLayoutTest {

    private static final String UNSUB = "https://example.com/u?t=abc";

    private final CrmTemplateRenderer renderer = new CrmTemplateRenderer();

    private static CrmContact contact(String center, String name) {
        return CrmContact.builder().centerName(center).contactName(name).province("Đà Nẵng").build();
    }

    private CrmTemplateRenderer.Rendered newsletter(String body, String heroUrl, String ctaUrl) {
        return renderer.render(CrmTemplateLayout.NEWSLETTER, "Bản tin", body, "Tóm tắt ngắn", heroUrl, "Ảnh bìa", "Đăng ký ngay",
                ctaUrl, "vi", contact("Sao Mai", "Lan"), UNSUB, "MoovPark JSC, 1 Nguyễn Văn Linh", CrmTemplateRenderer.Context.NONE);
    }

    @Test
    void letterHasNoBannerOrLogoButKeepsSignature() {
        var out = renderer.render(CrmTemplateLayout.LETTER, "Chào", "Xin chào {{contact_name}}", null, null, null, null, null,
                "vi", contact("Sao Mai", "Lan"), null, null, new CrmTemplateRenderer.Context("Minh", null));

        assertFalse(out.html().contains("<img"), "thư 1-1 không có ảnh");
        assertTrue(out.html().contains("Minh"), "chữ ký có tên người gửi");
        assertTrue(out.text().contains("Xin chào Lan"));
        assertTrue(out.text().contains("Minh"));
        assertFalse(out.text().toLowerCase().contains("unsubscribe") || out.text().toLowerCase().contains("huỷ đăng ký"),
                "thư 1-1 không có chân huỷ đăng ký");
    }

    @Test
    void newsletterHasLogoPreheaderFooterAndUnsubscribe() {
        var out = newsletter("Nội dung", null, null);

        assertTrue(out.html().contains("<!doctype html") || out.html().toLowerCase().contains("<!doctype html"));
        assertTrue(out.html().contains("moovpark-logo.png"), "header có logo");
        assertTrue(out.html().contains("Tóm tắt ngắn"), "preheader ẩn nằm trong HTML");
        assertTrue(out.html().contains("https://example.com/u?t=abc"), "có link huỷ đăng ký");
        assertTrue(out.html().contains("MoovPark JSC"), "có pháp nhân ở chân thư");
        assertTrue(out.text().contains("Huỷ đăng ký: " + UNSUB));
        assertTrue(out.text().contains("MoovPark JSC"));
    }

    @Test
    void newsletterRendersCtaButtonOnlyForHttps() {
        var ok = newsletter("x", "https://moovpark.com/hero.png", "https://moovpark.com/demo");
        assertTrue(ok.html().contains("Đăng ký ngay"));
        assertTrue(ok.html().contains("https://moovpark.com/demo"));
        assertTrue(ok.html().contains("https://moovpark.com/hero.png"));
        assertTrue(ok.text().contains("Đăng ký ngay: https://moovpark.com/demo"));

        var bad = newsletter("x", "http://evil.example/hero.png", "javascript:alert(1)");
        assertFalse(bad.html().contains("evil.example"), "ảnh http bị bỏ");
        assertFalse(bad.html().contains("javascript:"), "link javascript bị bỏ");
        assertFalse(bad.html().contains("Đăng ký ngay"), "không có nút khi link không hợp lệ");
    }

    @Test
    void orderedListBecomesNumberedTiles() {
        var out = newsletter("1. Đăng ký\n2. Chọn lớp\n3. Học thử", null, null);

        assertTrue(out.html().contains(">01<"));
        assertTrue(out.html().contains(">02<"));
        assertTrue(out.html().contains(">03<"));
        assertTrue(out.html().contains("Chọn lớp"));
    }

    @Test
    void eventMarkerMakesOrangeBoxAndIsHidden() {
        var event = newsletter("> [event] Webinar thứ 5 lúc 19:00", null, null);
        var plain = newsletter("> Ghi chú thường", null, null);

        assertTrue(event.html().contains("Webinar thứ 5"));
        assertFalse(event.html().contains("[event]"), "dấu hiệu không hiện ra cho khách");
        assertTrue(event.html().contains("class=\"mp-soft-o\""), "khung sự kiện màu cam");
        assertTrue(plain.html().contains("class=\"mp-soft-c\"") && !plain.html().contains("class=\"mp-soft-o\""), "khung thường màu cyan");
    }

    @Test
    void rawHtmlInBodyIsEscaped() {
        var out = newsletter("<script>alert(1)</script>\n\n<img src=x onerror=alert(1)>", null, null);

        assertFalse(out.html().contains("<script>alert(1)"));
        assertFalse(out.html().contains("<img src=x"));
    }

    @Test
    void fallbackFillsMissingValueWithoutDoubleEscaping() {
        var out = renderer.render("Chào {{contact_name|bạn}}", "Gửi {{center_name|Trung tâm A & B}}",
                contact(null, null), null);

        assertEquals("Chào bạn", out.subject());
        assertTrue(out.html().contains("Trung tâm A &amp; B"));
        assertFalse(out.html().contains("&amp;amp;"));
        assertEquals(List.of(), out.missing(), "đã có chữ dự phòng nên không tính là thiếu");
    }

    @Test
    void missingListsKnownVariablesWithoutFallbackOnly() {
        var out = renderer.render("Chào {{contact_name}}", "Từ {{owner_name}} và {{unknown_var}} tại {{province}}",
                contact("Sao Mai", null), null);

        assertEquals(List.of("contact_name", "owner_name"), out.missing());
    }

    @Test
    void ownerAndSenderVariablesComeFromContext() {
        var out = renderer.render("s", "Gặp {{owner_name}}, gửi bởi {{sender_name}}", contact("a", "b"), null,
                new CrmTemplateRenderer.Context("Minh", "Hà"));

        assertTrue(out.html().contains("Gặp Hà, gửi bởi Minh"));
        assertEquals(List.of(), out.missing());
    }

    @Test
    void subjectAndPreheaderNeverCarryLineBreaks() {
        var out = renderer.render(CrmTemplateLayout.NEWSLETTER, "Hello\r\nBcc: evil@example.com", "x", "pre\nheader",
                null, null, null, null, "en", contact("a", "b"), UNSUB, null, CrmTemplateRenderer.Context.NONE);

        assertFalse(out.subject().contains("\n") || out.subject().contains("\r"));
    }
}
