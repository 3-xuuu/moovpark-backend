package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ContentBlock — 1 khối nội dung tự do tenant chèn giữa các section gắn dữ liệu
 * (Pha C1). Mirror {@link AboutBlock} (POJO phẳng, không polymorphic) nhưng sống ở
 * {@code tenant_settings.content_blocks} (Map&lt;blockId, ContentBlock&gt;) thay vì
 * bảng riêng — vị trí trong landing quyết định bởi key {@code "block:<id>"} chèn vào
 * chính {@code layout_config} (List&lt;LayoutSection&gt;), không phải mảng thứ 2.
 *
 * <p>WHY tập type hẹp hơn plan gốc (chỉ richtext/image/spacer, CHƯA video/columns/
 * gallery/logos/cta/embed)? → Mỗi type cần renderer riêng + (với embed) sanitize
 * domain whitelist — làm cả 8 type cùng lúc không xong trong 1 lượt an toàn. 3 type
 * này đủ giá trị cốt lõi ("chèn đoạn chữ/ảnh/khoảng trắng tự do") và {@code richtext}
 * tái dùng ĐÚNG sanitizer đã chạy thật cho {@link AboutBlock} paragraph
 * (MarkdownRenderer.tsx — token-filter allowlist, KHÔNG parser DOM thật, xem comment
 * trong chính file đó). {@code embed} bị loại vì chưa có tiền lệ sanitize domain
 * iframe nào trong codebase để copy — xem TENANT_TEMPLATE_BUILDER_PLAN §C1 cảnh báo.
 *
 * <p>i18n: mỗi field TEXT dịch được định danh {@code <id>.<field>} trong
 * {@code tenant_settings.content_blocks_i18n} — cùng pattern {@code landing_copy_i18n}
 * / {@code nav_config_i18n}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ContentBlock {

    /** Id ổn định do FE sinh (uuid) — khoá i18n + khớp khi diff/reorder. */
    private String id;

    /** richtext | image | spacer */
    private String type;

    // richtext
    private String heading;
    /** Markdown — render qua MarkdownRenderer (FE), sanitizer allowlist đã có sẵn. */
    private String body;

    // image
    private String imageUrl;   // KHÔNG dịch
    private String caption;

    // spacer
    private String size;       // "sm"|"md"|"lg" — KHÔNG dịch

    /** Các field text cần dịch (non-blank), thứ tự ổn định. */
    public Map<String, String> translatableTexts() {
        Map<String, String> m = new LinkedHashMap<>();
        putIf(m, "heading", heading);
        putIf(m, "body", body);
        putIf(m, "caption", caption);
        return m;
    }

    public String getText(String field) {
        return switch (field) {
            case "heading" -> heading;
            case "body" -> body;
            case "caption" -> caption;
            default -> null;
        };
    }

    public void setText(String field, String v) {
        switch (field) {
            case "heading" -> heading = v;
            case "body" -> body = v;
            case "caption" -> caption = v;
            default -> { /* non-text field — bỏ qua */ }
        }
    }

    /** Bản sao nông (localize không đụng entity gốc — tránh dirty-checking ghi đè). */
    public ContentBlock copy() {
        return new ContentBlock(id, type, heading, body, imageUrl, caption, size);
    }

    private static void putIf(Map<String, String> m, String k, String v) {
        if (v != null && !v.isBlank()) m.put(k, v);
    }
}
