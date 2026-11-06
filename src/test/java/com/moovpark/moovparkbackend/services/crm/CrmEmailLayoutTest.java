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

    // ---------------------------------------------------------------- brand kit

    private static CrmBrand brand(String logo, String logoDark, String accent, String font, java.util.Map<String, String> social) {
        return new CrmBrand("Acme", logo, logoDark, 120, "#112233", "#445566", accent, "#222222", "#f0f0f0", "#0a0a0a", font,
                "Acme Co", "Learn more", null, "https://acme.example", "https://acme.example/privacy", social, "Dòng chữ chân thư", "PLAIN");
    }

    private CrmTemplateRenderer.Rendered withBrand(CrmTemplateLayout layout, CrmBrand brand, String ctaUrl) {
        return renderer.renderWithBrand(brand, layout, "Chào", "Xin chào **bạn** [link](https://acme.example/x)", "pre", null, null,
                "Đăng ký", ctaUrl, "vi", contact("Sao Mai", "Lan"), layout == CrmTemplateLayout.NEWSLETTER ? UNSUB : null,
                "Acme Co, 1 Main St", new CrmTemplateRenderer.Context("Minh", null));
    }

    @Test
    void brandColorsFontLogoAndFooterAppearInNewsletter() {
        var out = withBrand(CrmTemplateLayout.NEWSLETTER,
                brand("https://cdn.example/logo.png", null, "#ff0000", "GEORGIA", java.util.Map.of("facebook", "https://fb.example/acme")),
                "https://acme.example/go");

        assertTrue(out.html().contains("https://cdn.example/logo.png"), "logo của brand");
        assertFalse(out.html().contains("moovpark-logo.png"), "không còn logo mặc định");
        assertTrue(out.html().contains("#ff0000"), "màu nhấn ở nút");
        assertTrue(out.html().contains("#112233"), "màu chính ở link");
        assertTrue(out.html().contains("Georgia"), "font của brand");
        assertTrue(out.html().contains("Acme Co") && out.html().contains("Learn more"), "tên công ty và khẩu hiệu ở chân thư");
        assertTrue(out.html().contains("Dòng chữ chân thư"), "chữ chân thư");
        assertTrue(out.html().contains("https://fb.example/acme") && out.html().contains(">Facebook<"), "liên kết mạng xã hội");
        assertTrue(out.html().contains("https://acme.example/privacy"));
        assertFalse(out.html().contains("Edutainment for all"), "không còn khẩu hiệu MoovPark");
        assertTrue(out.html().contains("Acme Co, 1 Main St"), "địa chỉ pháp nhân");
    }

    @Test
    void darkLogoIsSwappedInByDarkModeCss() {
        var out = withBrand(CrmTemplateLayout.NEWSLETTER,
                brand("https://cdn.example/light.png", "https://cdn.example/dark.png", "#ff0000", "SYSTEM", java.util.Map.of()), null);

        assertTrue(out.html().contains("https://cdn.example/dark.png"));
        assertTrue(out.html().contains(".mp-logo-l{display:none!important}"), "bản sáng ẩn trong chế độ tối");
        assertFalse(out.html().contains(".mp-logo{background:#ffffff!important}"), "có logo tối thì không cần ô trắng");
    }

    @Test
    void noLogoShowsBrandNameAsTextAndNoBrokenImage() {
        var out = withBrand(CrmTemplateLayout.NEWSLETTER, brand(null, null, "#ff0000", "SYSTEM", java.util.Map.of()), null);

        assertFalse(out.html().contains("<img"), "không có logo thì không có thẻ ảnh");
        assertTrue(out.html().contains(">Acme<"), "tên thương hiệu bằng chữ ở đầu thư");
    }

    @Test
    void socialLinksOnlyHttpsAndKnownNetworks() {
        var out = withBrand(CrmTemplateLayout.NEWSLETTER,
                brand("https://cdn.example/logo.png", null, "#ff0000", "SYSTEM",
                        java.util.Map.of("facebook", "http://insecure.example", "tiktok", "https://tiktok.example/acme", "evil", "https://evil.example")),
                null);

        assertFalse(out.html().contains("insecure.example"), "http bị bỏ");
        assertFalse(out.html().contains("evil.example"), "mạng không có trong danh sách bị bỏ");
        assertTrue(out.html().contains("https://tiktok.example/acme"));
    }

    @Test
    void signerBlock_hasLogoWhenEnabled_andEscapesFields() {
        var layout = new CrmEmailLayout("MoovPark", "https://www.moovpark.com/images/branding/moovpark-logo.png",
                "https://moovpark.com", "", true, false);
        var signer = new CrmEmailLayout.Signer("Lan \"Trần\"", "Sales <Lead>", "090 123", "0901234567", null, null);
        String html = layout.signerBlock(layout.defaultBrand(), signer);

        assertTrue(html.contains("moovpark-logo.png"), "logo thương hiệu trong chữ ký");
        assertTrue(html.contains("width=\"120\""));
        assertTrue(html.contains("Sales &lt;Lead&gt;"));
        assertFalse(html.contains("<Lead>"));
        assertTrue(html.contains("tel:090123"));
        assertTrue(html.contains("https://zalo.me/0901234567"));

        var noLogo = CrmEmailLayout.withDefaults().signerBlock(layout.defaultBrand(), signer);
        assertFalse(noLogo.contains("<img"), "tắt cờ signature-logo thì không có ảnh");
    }

    @Test
    void newsletterLayoutOneToOne_getsSingleSignerBlock() {
        var signer = new CrmEmailLayout.Signer("Lan Trần", "Sales", "0901234567", null, null, null);
        var out = renderer.render(CrmTemplateLayout.NEWSLETTER, "Bản tin", "Nội dung", null, null, null, null, null, "vi",
                contact("Sao Mai", "Lan"), null, null, new CrmTemplateRenderer.Context("Lan Trần", null).withSigner(signer));
        assertEquals(1, out.html().split("Lan Trần", -1).length - 1, "chữ ký xuất hiện đúng một lần trong HTML");
        assertTrue(out.html().contains("tel:0901234567"));
        assertEquals(1, out.text().split("\n-- \n", -1).length - 1, "bản chữ có đúng một khối chữ ký");
        assertTrue(out.text().contains("0901234567"));
        assertFalse(out.text().contains("<"), "bản chữ không lẫn thẻ HTML của chữ ký");
    }

    @Test
    void letterUsesBrandNameAndFontInPlainSignature() {
        var out = withBrand(CrmTemplateLayout.LETTER, brand("https://cdn.example/logo.png", null, "#ff0000", "ARIAL", java.util.Map.of()), null);

        assertFalse(out.html().contains("<img"), "thư 1-1 vẫn không có ảnh dù brand có logo");
        assertTrue(out.html().contains("Acme"), "chữ ký dùng tên thương hiệu của brand");
        assertFalse(out.html().contains("MoovPark"));
        assertTrue(out.text().contains("Acme"));
    }
}
