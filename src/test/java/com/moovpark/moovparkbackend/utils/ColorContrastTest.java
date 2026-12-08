package com.moovpark.moovparkbackend.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColorContrastTest {

    @Test
    @DisplayName("Chữ trắng trên nền tối, chữ tối trên nền sáng, mọi nền đều đạt tương phản tối thiểu 4.5")
    void readableTextHasEnoughContrast() {
        assertEquals("#ffffff", ColorContrast.readableText("#0b1f3a"));
        assertEquals("#ffffff", ColorContrast.readableText("#1d4ed8"));
        assertEquals("#000000", ColorContrast.readableText("#127bf9"), "xanh MoovPark: chữ tối tương phản cao hơn chữ trắng");
        assertEquals("#000000", ColorContrast.readableText("#fde047"));
        assertEquals("#000000", ColorContrast.readableText("#ffffff"));
        // Quét thô không gian màu: lựa chọn của hàm luôn đạt ngưỡng chữ thường của WCAG AA.
        for (int r = 0; r <= 255; r += 51) {
            for (int g = 0; g <= 255; g += 51) {
                for (int b = 0; b <= 255; b += 51) {
                    String bg = String.format("#%02x%02x%02x", r, g, b);
                    String fg = ColorContrast.readableText(bg);
                    double ratio = ColorContrast.ratio(ColorContrast.luminance(fg), ColorContrast.luminance(bg));
                    assertTrue(ratio >= 4.5, bg + " với " + fg + " chỉ đạt " + ratio);
                }
            }
        }
    }

    @Test
    @DisplayName("Màu sai định dạng bị từ chối; chữ mặc định là chữ tối")
    void invalidColors() {
        assertFalse(ColorContrast.isHex("red"));
        assertFalse(ColorContrast.isHex("#fff"));
        assertFalse(ColorContrast.isHex("#12345g"));
        assertFalse(ColorContrast.isHex("#123456; background:url(x)"));
        assertFalse(ColorContrast.isHex(null));
        assertEquals("#000000", ColorContrast.readableText("không phải màu"));
        assertEquals("#abcdef", ColorContrast.normalize("#ABCDEF"));
        assertThrows(IllegalArgumentException.class, () -> ColorContrast.normalize("#abc"));
    }
}
