package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AboutBlock — 1 khối nội dung động của trang "Về chúng tôi" (About page builder).
 *
 * <p>Lưu thành mảng JSON trong {@code about_pages.blocks} — mirror {@link LayoutSection}
 * (POJO + JSON column, không bảng riêng). Tenant tự thêm/bớt/sắp xếp khối để trang
 * About "làm được nhiều hơn" thay vì template cứng.</p>
 *
 * <p>WHY 1 POJO phẳng cho mọi type (không polymorphic class-per-type)?
 *   → JSON serialize/deserialize đơn giản (Jackson không cần @JsonTypeInfo), FE gửi
 *     nguyên object. Field không dùng cho type đó = null (đã {@code JsonInclude.NON_NULL}).</p>
 *
 * <p>i18n: mỗi field TEXT dịch được định danh bằng composite key {@code <id>.<field>}
 *   trong {@code about_pages.blocks_i18n} (Map&lt;key, Map&lt;lang,text&gt;&gt;) — cùng
 *   pattern landing_copy_i18n. Field non-text (id/type/imageUrl/value/icon) KHÔNG dịch.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AboutBlock {

    /** Id ổn định do FE sinh (uuid) — khóa i18n + match khi diff/reorder. */
    private String id;

    /** paragraph | image | quote | stat | value */
    private String type;

    // paragraph
    private String heading;
    private String body;

    // image
    private String imageUrl;   // KHÔNG dịch
    private String caption;

    // quote
    private String author;

    // stat
    private String value;      // KHÔNG dịch (số/"500+")
    private String label;

    // value card
    private String icon;       // KHÔNG dịch (tên lucide)
    private String title;
    private String desc;

    /** Các field text cần dịch (non-blank), thứ tự ổn định. Key = tên field. */
    public Map<String, String> translatableTexts() {
        Map<String, String> m = new LinkedHashMap<>();
        putIf(m, "heading", heading);
        putIf(m, "body", body);
        putIf(m, "caption", caption);
        putIf(m, "author", author);
        putIf(m, "label", label);
        putIf(m, "title", title);
        putIf(m, "desc", desc);
        return m;
    }

    public String getText(String field) {
        return switch (field) {
            case "heading" -> heading;
            case "body" -> body;
            case "caption" -> caption;
            case "author" -> author;
            case "label" -> label;
            case "title" -> title;
            case "desc" -> desc;
            default -> null;
        };
    }

    public void setText(String field, String v) {
        switch (field) {
            case "heading" -> heading = v;
            case "body" -> body = v;
            case "caption" -> caption = v;
            case "author" -> author = v;
            case "label" -> label = v;
            case "title" -> title = v;
            case "desc" -> desc = v;
            default -> { /* non-text field — bỏ qua */ }
        }
    }

    /** Bản sao nông (để localize không đụng entity gốc — tránh dirty-checking ghi đè). */
    public AboutBlock copy() {
        return new AboutBlock(id, type, heading, body, imageUrl, caption, author, value, label, icon, title, desc);
    }

    private static void putIf(Map<String, String> m, String k, String v) {
        if (v != null && !v.isBlank()) m.put(k, v);
    }
}
