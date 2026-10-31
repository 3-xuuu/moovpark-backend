package com.moovpark.moovparkbackend.services.crm;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Chuẩn hoá chữ để so khớp: bỏ dấu, "đ" thành "d", chữ thường, gộp khoảng trắng và dấu câu.
 *
 * <p>WHY một hàm dùng chung: tên tỉnh, tên nước và tên trung tâm do người gõ tay ("Đà Nẵng", "da nang", "ĐÀ NẴNG ")
 * và mỗi nơi tự chuẩn hoá một kiểu thì cùng một chữ ra hai khoá khác nhau. Lưu ý Java không tách "đ" bằng NFD vì
 * đó là chữ cái riêng, nên phải đổi tay.</p>
 */
public final class CrmText {

    private CrmText() {
    }

    /** {@code "  Thừa Thiên-Huế "} → {@code "thua thien hue"}; null → chuỗi rỗng. */
    public static String fold(String raw) {
        if (raw == null) return "";
        String s = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
        return s.replaceAll("[^a-z0-9]+", " ").trim();
    }
}
