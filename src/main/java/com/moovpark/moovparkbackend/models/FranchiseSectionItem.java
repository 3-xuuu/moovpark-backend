package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * FranchiseSectionItem — 1 item động của trang nhượng quyền, dùng chung cho 2 loại
 * section: HÀNG CHỈ SỐ (value + label) và GRID WHY-CHOOSE (icon + title + description).
 *
 * <p>WHY 1 POJO phẳng cho cả hai (mirror {@link AboutBlock})?
 *   → JSON serialize đơn giản, FE gửi nguyên object; field không dùng = null
 *     (đã {@code JsonInclude.NON_NULL}). Lưu thành mảng JSON trong cột
 *     {@code franchise_pages.stats} / {@code franchise_pages.features}.</p>
 *
 * <p>i18n: field TEXT dịch được định danh bằng composite key {@code <id>.<field>}
 *   trong {@code franchise_pages.sections_i18n} — cùng pattern about_page.blocks_i18n.
 *   Field non-text (id/value/icon) KHÔNG dịch. {@code value} = số ("350+", "$1M")
 *   giữ nguyên; chỉ {@code label}/{@code title}/{@code description} dịch.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FranchiseSectionItem {

    /** Id ổn định do FE sinh (uuid) — khóa i18n + match khi diff/reorder. */
    private String id;

    // stat
    private String value;        // KHÔNG dịch (số/"$1,043,656")
    private String label;

    // feature card
    private String icon;         // KHÔNG dịch (tên icon whitelist)
    private String title;
    private String description;

    /** Các field text cần dịch (non-blank), thứ tự ổn định. Key = tên field. */
    public Map<String, String> translatableTexts() {
        Map<String, String> m = new LinkedHashMap<>();
        putIf(m, "label", label);
        putIf(m, "title", title);
        putIf(m, "description", description);
        return m;
    }

    public String getText(String field) {
        return switch (field) {
            case "label" -> label;
            case "title" -> title;
            case "description" -> description;
            default -> null;
        };
    }

    public void setText(String field, String v) {
        switch (field) {
            case "label" -> label = v;
            case "title" -> title = v;
            case "description" -> description = v;
            default -> { /* non-text field — bỏ qua */ }
        }
    }

    /** Bản sao nông (localize không đụng entity gốc — tránh dirty-checking ghi đè). */
    public FranchiseSectionItem copy() {
        return new FranchiseSectionItem(id, value, label, icon, title, description);
    }

    private static void putIf(Map<String, String> m, String k, String v) {
        if (v != null && !v.isBlank()) m.put(k, v);
    }
}
