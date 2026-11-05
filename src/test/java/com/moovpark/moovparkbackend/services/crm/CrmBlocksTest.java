package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kiểm khối và dựng khung BLOCKS. */
class CrmBlocksTest {

    private static final String UNSUB = "https://example.com/u?t=abc";
    private final CrmTemplateRenderer renderer = new CrmTemplateRenderer();

    private static Block b(String type, String... kv) {
        Map<String, String> props = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) props.put(kv[i], kv[i + 1]);
        return new Block(type, props, null);
    }

    private static Block columns(List<Block> left, List<Block> right) {
        return new Block("columns", Map.of(), List.of(left, right));
    }

    private CrmTemplateRenderer.Rendered render(List<Block> blocks) {
        return renderer.render(CrmTemplateLayout.BLOCKS, "Chào", "", "pre", null, null, null, null, "vi",
                CrmContact.builder().centerName("Sao Mai").contactName("Lan").build(), UNSUB, "Công ty X, 1 Phố Y",
                CrmTemplateRenderer.Context.NONE, CrmBlocks.toJson(CrmBlocks.validate(blocks)));
    }

    @Test
    @DisplayName("Mọi loại khối dựng ra HTML; biến thay trong chữ, escape giá trị, có chân thư và link huỷ đăng ký")
    void rendersAllBlockTypes() {
        var out = render(List.of(
                b("header"),
                b("heading", "text", "Xin chào {{contact_name}}", "level", "1", "align", "center"),
                b("text", "markdown", "Gửi **{{center_name}}**"),
                b("image", "url", "https://cdn.example/a.png", "alt", "Ảnh", "width", "60", "link", "https://example.com/x"),
                b("button", "label", "Đăng ký", "url", "https://example.com/go", "align", "center"),
                b("divider"),
                b("spacer", "height", "30"),
                columns(List.of(b("text", "markdown", "Cột trái")), List.of(b("button", "label", "Cột phải", "url", "https://example.com/r"))),
                b("social"),
                b("footer")));

        String html = out.html();
        assertTrue(html.contains("Xin chào Lan"));
        assertTrue(html.contains("<strong>Sao Mai</strong>"));
        assertTrue(html.contains("https://cdn.example/a.png") && html.contains("href=\"https://example.com/x\""));
        assertTrue(html.contains("Đăng ký") && html.contains("https://example.com/go"));
        assertTrue(html.contains("Cột trái") && html.contains("Cột phải"));
        assertTrue(html.contains("class=\"mp-col\""), "cột co lại trên điện thoại");
        assertTrue(html.contains(UNSUB), "chân thư có link huỷ đăng ký");
        assertTrue(html.contains("Công ty X, 1 Phố Y"), "địa chỉ pháp nhân");
        assertTrue(out.text().contains("Xin chào Lan") && out.text().contains("Đăng ký: https://example.com/go"));
        assertTrue(out.text().contains("Huỷ đăng ký: " + UNSUB));
        assertEquals(List.of(), out.missing());
    }

    @Test
    @DisplayName("Thiếu khối footer: tự thêm chân thư, người soạn không gỡ được link huỷ đăng ký")
    void footerIsAlwaysPresent() {
        var out = render(List.of(b("text", "markdown", "Chỉ có một đoạn")));

        assertTrue(out.html().contains(UNSUB));
        assertTrue(out.html().contains("Công ty X, 1 Phố Y"));
        assertEquals(1, out.html().split("Huỷ đăng ký", -1).length - 1, "đúng một chân thư");
    }

    @Test
    @DisplayName("Chữ xấu bị escape; biến thiếu được báo; giá trị khách không phá thẻ")
    void escapesAndReportsMissing() {
        var out = renderer.render(CrmTemplateLayout.BLOCKS, "s", "", null, null, null, null, null, "vi",
                CrmContact.builder().centerName("<script>x</script>").build(), UNSUB, "X", CrmTemplateRenderer.Context.NONE,
                CrmBlocks.toJson(List.of(b("heading", "text", "{{center_name}} & {{contact_name}}"), b("text", "markdown", "<img src=x onerror=1> {{center_name}}"))));

        assertFalse(out.html().contains("<script>x"), "giá trị biến bị escape trong tiêu đề");
        assertFalse(out.html().contains("<img src=x"), "HTML thô trong markdown bị escape");
        assertTrue(out.html().contains("&lt;script&gt;x&lt;/script&gt; &amp; "));
        assertEquals(List.of("contact_name"), out.missing());
    }

    @Test
    @DisplayName("Kiểm: loại lạ, thuộc tính lạ, URL http, căn lề lạ, thiếu nhãn nút, cột sai, quá 40 khối")
    void validationRejectsBadInput() {
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("script"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("text", "onclick", "x"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("image", "url", "http://insecure.example/a.png"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("image", "url", "https://x.example/a b.png"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("button", "label", "Bấm", "url", "javascript:alert(1)"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("button", "url", "https://x.example"))), "thiếu chữ nút");
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("heading", "text", "x", "align", "justify"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("spacer", "height", "500"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(new Block("columns", Map.of(), List.of(List.of())))), "cột phải đủ hai");
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(
                columns(List.of(b("footer")), List.of()))), "footer không đặt trong cột");
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(
                columns(List.of(columns(List.of(), List.of())), List.of()))), "không lồng cột trong cột");

        List<Block> many = new ArrayList<>();
        for (int i = 0; i < 41; i++) many.add(b("divider"));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(many));
        many.remove(40);
        assertEquals(40, CrmBlocks.validate(many).size());
    }

    @Test
    @DisplayName("Chân thư chỉ một khối và ở cuối; HTML dựng ra có hàng đóng đủ (không lồng hàng sau chân thư)")
    void footerMustBeSingleAndLast() {
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("footer"), b("text", "markdown", "sau chân thư"))));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(List.of(b("footer"), b("footer"))));
        assertEquals(2, CrmBlocks.validate(List.of(b("text", "markdown", "x"), b("footer"))).size());

        for (var blocks : List.of(List.of(b("text", "markdown", "x"), b("footer")), List.of(b("text", "markdown", "x")))) {
            String html = render(blocks).html();
            assertEquals(html.split("<tr", -1).length, html.split("</tr>", -1).length, "mọi <tr> đều có </tr>");
            assertEquals(html.split("<td", -1).length, html.split("</td>", -1).length, "mọi <td> đều có </td>");
        }
    }

    @Test
    @DisplayName("Trần kích thước: thứ lưu được thì đọc lại được (validate dùng cùng trần với parse)")
    void totalSizeCapMatchesParse() {
        List<Block> big = new ArrayList<>();
        for (int i = 0; i < 12; i++) big.add(b("text", "markdown", "x".repeat(19_000)));
        assertThrows(BusinessException.class, () -> CrmBlocks.validate(big));

        List<Block> ok = new ArrayList<>();
        for (int i = 0; i < 5; i++) ok.add(b("text", "markdown", "x".repeat(19_000)));
        assertEquals(ok, CrmBlocks.parse(CrmBlocks.toJson(CrmBlocks.validate(ok))));
    }

    @Test
    @DisplayName("Chuẩn hoá: cắt khoảng trắng, bỏ thuộc tính trống; JSON đi và về giữ nguyên")
    void normalizesAndRoundTrips() {
        var clean = CrmBlocks.validate(List.of(b("heading", "text", "  Chào  ", "align", "")));
        assertEquals(Map.of("text", "Chào"), clean.get(0).props());
        assertEquals(clean, CrmBlocks.parse(CrmBlocks.toJson(clean)));
        assertEquals(List.of(), CrmBlocks.parse(null));
        assertThrows(BusinessException.class, () -> CrmBlocks.parse("{không phải json"));
    }

    @Test
    @DisplayName("Màu nút lấy từ brand: nền nhấn sáng thì chữ nút tối")
    void buttonUsesBrandAccent() {
        var out = render(List.of(b("button", "label", "Đi", "url", "https://example.com/go")));
        assertTrue(out.html().contains(CrmEmailLayout.withDefaults().defaultBrand().accent()));
    }
}
