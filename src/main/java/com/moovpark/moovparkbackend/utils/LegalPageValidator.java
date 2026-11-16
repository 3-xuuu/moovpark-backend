package com.moovpark.moovparkbackend.utils;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.LegalDoc;
import com.moovpark.moovparkbackend.models.LegalSection;

import java.util.Map;
import java.util.Set;

/**
 * LegalPageValidator — rào chắn server-side cho nội dung 3 trang pháp lý. Mirror
 * {@link ContentBlockValidator}: đây là surface public (subdomain khách), không phải
 * admin-only, nên KHÔNG tin FE đã chặn.
 *
 * <p>KHÔNG sanitize HTML ở đây: nội dung render dưới dạng text thuần trong JSX
 * (không {@code dangerouslySetInnerHTML}, khác {@code ContentBlock.body} vốn đi qua
 * MarkdownRenderer) — React tự escape. Validator chỉ chặn lạm dụng: pageKey lạ,
 * số lượng, độ dài, thiếu id.
 */
public final class LegalPageValidator {

    /** Đúng 3 trang pháp lý đang có route — pageKey lạ = từ chối, không âm thầm lưu rác. */
    public static final Set<String> VALID_PAGE_KEYS = Set.of("privacy", "refund", "terms");

    private static final int MAX_SECTIONS = 30;
    private static final int MAX_ITEMS_PER_SECTION = 30;
    private static final int MAX_TITLE_LENGTH = 200;
    private static final int MAX_SUBTITLE_LENGTH = 1000;
    private static final int MAX_HEADER_LENGTH = 300;
    private static final int MAX_ITEM_LENGTH = 3000;

    private LegalPageValidator() {}

    public static void validate(Map<String, LegalDoc> pages) {
        if (pages == null) return;
        for (Map.Entry<String, LegalDoc> e : pages.entrySet()) {
            String pageKey = e.getKey();
            if (!VALID_PAGE_KEYS.contains(pageKey)) {
                throw new BusinessException("Invalid legal page: " + pageKey);
            }
            LegalDoc doc = e.getValue();
            if (doc == null) continue;
            if (doc.getBadge() == null && doc.getTitle() == null && doc.getSubtitle() == null
                    && doc.getSections() == null) {
                // Body lạ (field không thuộc LegalDoc) bị Jackson bỏ qua → doc rỗng: từ chối thay vì lưu im lặng.
                throw new BusinessException("Page \"" + pageKey + "\" has no valid content");
            }

            checkLength(doc.getBadge(), MAX_TITLE_LENGTH, "Label of page \"" + pageKey + "\"");
            checkLength(doc.getTitle(), MAX_TITLE_LENGTH, "Title of page \"" + pageKey + "\"");
            checkLength(doc.getSubtitle(), MAX_SUBTITLE_LENGTH, "Description of page \"" + pageKey + "\"");

            if (doc.getSections() == null) continue;
            if (doc.getSections().size() > MAX_SECTIONS) {
                throw new BusinessException("Trang \"" + pageKey + "\" has too many sections (maximum " + MAX_SECTIONS + ")");
            }
            for (LegalSection s : doc.getSections()) {
                if (s == null) continue;
                if (s.getId() == null || s.getId().isBlank()) {
                    throw new BusinessException("A section on page \"" + pageKey + "\" is missing an id");
                }
                checkLength(s.getHeader(), MAX_HEADER_LENGTH, "Section title on page \"" + pageKey + "\"");
                if (s.getItems() == null) continue;
                if (s.getItems().size() > MAX_ITEMS_PER_SECTION) {
                    throw new BusinessException("Section \"" + s.getHeader() + "\" has too many lines (maximum "
                            + MAX_ITEMS_PER_SECTION + ")");
                }
                for (String item : s.getItems()) {
                    checkLength(item, MAX_ITEM_LENGTH, "A line on page \"" + pageKey + "\"");
                }
            }
        }
    }

    private static void checkLength(String value, int max, String what) {
        if (value != null && value.length() > max) {
            throw new BusinessException(what + " is too long (maximum " + max + " characters)");
        }
    }
}
