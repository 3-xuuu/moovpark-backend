package com.moovpark.moovparkbackend.models.enums;

/**
 * Khung hiển thị của mẫu thư. LETTER trông như thư người viết (không banner, không ảnh, để vào hộp Chính của Gmail);
 * NEWSLETTER là bản tin có header logo, dải 3 màu, hero, nút và chân thư. BLOCKS là bản tin dựng từ các khối kéo-thả
 * (chỉ dành cho mẫu chiến dịch).
 */
public enum CrmTemplateLayout {
    LETTER,
    NEWSLETTER,
    BLOCKS;

    /** Mẫu cũ chưa chọn khung: thư chiến dịch là bản tin, thư 1:1 là thư tay. */
    public static CrmTemplateLayout defaultFor(CrmTemplateKind kind) {
        return kind == CrmTemplateKind.CAMPAIGN ? NEWSLETTER : LETTER;
    }
}
