package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailLayoutBrandTest {

    @Test
    @DisplayName("Không có thương hiệu: khung MoovPark như cũ (chữ MoovPark, không ảnh)")
    void defaultFrameUnchanged() {
        String html = EmailLayout.wrap("Tiêu đề", "<p>x</p>");
        assertTrue(html.contains(">MoovPark</span>"));
        assertFalse(html.contains("<img"));
        assertTrue(html.contains("This is an automated message from MoovPark"));
    }

    @Test
    @DisplayName("Có thương hiệu: logo thay chữ MoovPark, dải đầu theo màu nền, chân trang riêng nằm trên dòng thông báo tự động")
    void brandedFrame() {
        var brand = new EmailLayout.Brand("https://cdn.example.test/crm-forms/logo.png", "#e11d48", "#fde047", "Liên hệ: hello@sukien.vn");
        String html = EmailLayout.wrap("Tiêu đề", "<p>x</p>", brand);
        assertTrue(html.contains("<img src=\"https://cdn.example.test/crm-forms/logo.png\""));
        assertFalse(html.contains(">MoovPark</span>"));
        assertTrue(html.contains("background-color:#fde047"));
        assertTrue(html.indexOf("hello@sukien.vn") < html.indexOf("This is an automated message"));
    }

    @Test
    @DisplayName("Không logo: chữ MoovPark trên dải màu nền có màu chữ đọc được (nền sáng thì chữ tối)")
    void fallbackTextReadable() {
        String html = EmailLayout.wrap("T", "<p>x</p>", new EmailLayout.Brand(null, null, "#fde047", null));
        assertTrue(html.contains("color:#000000\">MoovPark</span>"));
        String dark = EmailLayout.wrap("T", "<p>x</p>", new EmailLayout.Brand(null, null, "#0b1f3a", null));
        assertTrue(dark.contains("color:#ffffff\">MoovPark</span>"));
    }

    @Test
    @DisplayName("Dữ liệu thương hiệu không thoát được khỏi thuộc tính hay thẻ: logo có dấu nháy, chân trang có HTML, màu có CSS chèn")
    void brandIsEscaped() {
        var brand = new EmailLayout.Brand("https://cdn.example.test/a.png\" onerror=\"alert(1)", "#123456;background:url(x)",
                "#123456\"><script>", "<script>alert(1)</script>");
        String html = EmailLayout.wrap("T", "<p>x</p>", brand);
        assertFalse(html.contains("onerror=\"alert"), "dấu nháy trong URL logo phải bị thoát");
        assertFalse(html.contains("<script>"), "HTML trong chân trang phải bị thoát");
        assertFalse(html.contains("url(x)"));
        // Màu sai định dạng bị bỏ, dùng màu MoovPark.
        assertTrue(html.contains("background-color:#0b1f3a"));
    }

    @Test
    @DisplayName("Nút theo màu nhấn, chữ nút tự chọn để đọc được; màu sai thì xanh MoovPark")
    void buttonAccent() {
        String yellow = EmailLayout.button("https://x.test/t", "Xem vé", "#fde047");
        assertTrue(yellow.contains("background-color:#fde047"));
        assertTrue(yellow.contains("color:#000000"));
        String dark = EmailLayout.button("https://x.test/t", "Xem vé", "#7f1d1d");
        assertTrue(dark.contains("color:#ffffff"));
        String bad = EmailLayout.button("https://x.test/t", "Xem vé", "nope");
        assertTrue(bad.contains("background-color:#127BF9"));
        assertTrue(EmailLayout.button("https://x.test/t", "Xem vé").contains("background-color:#127BF9"));
    }

    @Test
    @DisplayName("Logo có chữ thay thế là tên sự kiện (đã thoát), để khi thư chặn ảnh dải đầu vẫn có chữ")
    void logoAltCarriesName() {
        String html = EmailLayout.wrap("T", "<p>x</p>", new EmailLayout.Brand("https://cdn.example.test/a.png", null, null, null, "Hội \"thảo\" <b>1</b>"));
        assertTrue(html.contains("alt=\"Hội &quot;thảo&quot; &lt;b&gt;1&lt;/b&gt;\""), html);
    }
}
