package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LegalDoc — nội dung 1 trang pháp lý do CHÍNH tenant soạn, sống ở
 * {@code tenant_settings.legal_pages} (Map&lt;pageKey, LegalDoc&gt; với pageKey ∈
 * {privacy, refund, terms}).
 *
 * <p><b>Vấn đề đang vá:</b> trước cột này, 3 trang {@code /privacy} {@code /refund}
 * {@code /terms} đọc nội dung từ DICTIONARY TĨNH phía FE
 * ({@code dict.standard.privacy}...) — nghĩa là MỌI tenant hiển thị CÙNG một bản
 * chính sách, và bản tiếng Việt còn nêu đích danh tên một trung tâm cụ thể. Với
 * văn bản pháp lý thì đó không phải bất tiện về nội dung, mà là trang tenant A
 * đang công bố cam kết của tenant B.
 *
 * <p><b>Shape khớp UI có sẵn, không tổng quát hoá:</b> {@code badge/title/subtitle}
 * + {@code sections[]} ({@link LegalSection}) mirror ĐÚNG cấu trúc dictionary mà 3
 * template đang render, nên giao diện public giữ nguyên 100% và tenant chưa nhập
 * gì thì fallback về dictionary như cũ (không có bước migration dữ liệu nào).
 *
 * <p>i18n: mỗi field TEXT dịch được định danh bằng composite key
 * {@code "<sectionId>.header"} / {@code "<sectionId>.i<index>"} / {@code "title"} /
 * {@code "subtitle"} / {@code "badge"}, lưu trong {@code legal_pages_i18n} — cùng
 * pattern {@code content_blocks_i18n} / {@code nav_config_i18n}. Khoá i18n KHÔNG
 * mang pageKey vì bản thân map i18n đã được gọi theo từng trang (xem
 * {@code TenantServiceImpl.localizeLegalPages}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LegalDoc {

    /** Nhãn nhỏ phía trên tiêu đề, vd "Bảo Mật". */
    private String badge;

    /** Tiêu đề trang, vd "Chính Sách Bảo Mật". */
    private String title;

    /** Đoạn mô tả dưới tiêu đề. */
    private String subtitle;

    /** Các mục nội dung, thứ tự = thứ tự hiển thị. */
    private List<LegalSection> sections;

    /**
     * Các field text cần dịch (non-blank), khoá composite ổn định theo sectionId.
     * Thứ tự chèn ổn định để log/diff đọc được.
     */
    public Map<String, String> translatableTexts() {
        Map<String, String> m = new LinkedHashMap<>();
        putIf(m, "badge", badge);
        putIf(m, "title", title);
        putIf(m, "subtitle", subtitle);
        if (sections != null) {
            for (LegalSection s : sections) {
                if (s == null || s.getId() == null || s.getId().isBlank()) continue;
                putIf(m, s.getId() + ".header", s.getHeader());
                if (s.getItems() != null) {
                    for (int i = 0; i < s.getItems().size(); i++) {
                        putIf(m, s.getId() + ".i" + i, s.getItems().get(i));
                    }
                }
            }
        }
        return m;
    }

    /** Đọc lại 1 field theo đúng khoá mà {@link #translatableTexts()} sinh ra (dùng khi diff). */
    public String getText(String key) {
        return translatableTexts().get(key);
    }

    /**
     * Ghi 1 field theo đúng khoá mà {@link #translatableTexts()} sinh ra — dùng khi
     * áp i18n (mirror {@code ContentBlock.setText}). Khoá không khớp gì thì bỏ qua im
     * lặng: i18n cache có thể còn khoá của mục đã bị xoá, và đó không phải lỗi.
     */
    public void setText(String key, String value) {
        if (key == null) return;
        switch (key) {
            case "badge" -> { badge = value; return; }
            case "title" -> { title = value; return; }
            case "subtitle" -> { subtitle = value; return; }
            default -> { /* rơi xuống nhánh section bên dưới */ }
        }
        int dot = key.lastIndexOf('.');
        if (dot <= 0 || sections == null) return;
        String sectionId = key.substring(0, dot);
        String field = key.substring(dot + 1);
        for (LegalSection s : sections) {
            if (s == null || !sectionId.equals(s.getId())) continue;
            if ("header".equals(field)) {
                s.setHeader(value);
            } else if (field.startsWith("i") && s.getItems() != null) {
                try {
                    int idx = Integer.parseInt(field.substring(1));
                    if (idx >= 0 && idx < s.getItems().size()) s.getItems().set(idx, value);
                } catch (NumberFormatException ignored) {
                    // Khoá lạ (không phải "i<số>") — bỏ qua, xem javadoc.
                }
            }
            return;
        }
    }

    /** Bản sao sâu vừa đủ — dùng khi áp i18n để KHÔNG mutate entity đang quản lý bởi JPA. */
    public LegalDoc copy() {
        List<LegalSection> copied = null;
        if (sections != null) {
            copied = new ArrayList<>(sections.size());
            for (LegalSection s : sections) {
                copied.add(s == null ? null : s.copy());
            }
        }
        return new LegalDoc(badge, title, subtitle, copied);
    }

    private static void putIf(Map<String, String> m, String key, String value) {
        if (value != null && !value.isBlank()) m.put(key, value);
    }
}
