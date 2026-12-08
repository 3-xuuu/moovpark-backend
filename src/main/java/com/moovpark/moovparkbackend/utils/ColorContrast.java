package com.moovpark.moovparkbackend.utils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chọn màu chữ đọc rõ trên một màu nền theo độ tương phản WCAG 2.x. Dùng cho giao diện riêng của form và cho thư: người sửa
 * chỉ chọn màu nền hoặc màu nhấn, màu chữ do máy tính nên không thể ra cặp màu không đọc được.
 */
public final class ColorContrast {

    private static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");
    public static final String DARK_TEXT = "#000000";
    public static final String LIGHT_TEXT = "#ffffff";

    private ColorContrast() {
    }

    public static boolean isHex(String color) {
        return color != null && HEX.matcher(color).matches();
    }

    /** Chuẩn hoá về chữ thường; sai định dạng ném {@link IllegalArgumentException}. */
    public static String normalize(String color) {
        if (!isHex(color)) throw new IllegalArgumentException("color");
        return color.toLowerCase(Locale.ROOT);
    }

    /** Trắng hoặc đen thuần (đen thuần là mức duy nhất bảo đảm mọi nền đạt 4.5, kể cả nền tông trung), tuỳ màu nào có độ tương phản cao hơn trên {@code backgroundHex}; nền không hợp lệ thì chữ tối. */
    public static String readableText(String backgroundHex) {
        if (!isHex(backgroundHex)) return DARK_TEXT;
        double bg = luminance(backgroundHex);
        return ratio(luminance(LIGHT_TEXT), bg) >= ratio(luminance(DARK_TEXT), bg) ? LIGHT_TEXT : DARK_TEXT;
    }

    public static double luminance(String hex) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) {
            double v = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            c[i] = v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }

    public static double ratio(double a, double b) {
        double hi = Math.max(a, b);
        double lo = Math.min(a, b);
        return (hi + 0.05) / (lo + 0.05);
    }
}
