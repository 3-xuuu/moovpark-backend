package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmForm;
import com.moovpark.moovparkbackend.utils.ColorContrast;

/**
 * Giao diện riêng của một form: logo, ảnh bìa, màu nhấn, màu nền, chân trang. Dùng chung cho trang form, trang vé và thư vé,
 * nên một sự kiện mang cùng một thương hiệu từ lúc điền form đến lúc nhận thư.
 *
 * <p>Màu chữ KHÔNG nhập tay: tính từ màu nền theo độ tương phản WCAG, để người sửa không thể chọn cặp màu đọc không được.</p>
 */
public final class CrmFormTheme {

    private CrmFormTheme() {
    }

    /** Dạng trả cho web và thư. Mọi trường có thể null (dùng mặc định MoovPark). */
    public record Theme(String logoUrl, String coverUrl, String accentColor, String backgroundColor, String footerText) {
        public boolean isEmpty() {
            return logoUrl == null && coverUrl == null && accentColor == null && backgroundColor == null && footerText == null;
        }
    }

    public static Theme of(CrmForm f) {
        return new Theme(f.getThemeLogoUrl(), f.getThemeCoverUrl(), f.getThemeAccent(), f.getThemeBackground(), f.getThemeFooter());
    }

    public static boolean isHex(String color) {
        return ColorContrast.isHex(color);
    }

    static String normalizeColor(String color) {
        return ColorContrast.normalize(color);
    }
}
