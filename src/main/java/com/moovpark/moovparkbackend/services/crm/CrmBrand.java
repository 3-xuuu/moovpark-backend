package com.moovpark.moovparkbackend.services.crm;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Thương hiệu đã được xác định cho MỘT thư: giá trị sau khi ghép "ghi đè theo nước" lên "mặc định toàn cầu" lên cấu hình
 * yml. Khung thư ({@link CrmEmailLayout}) chỉ đọc record này, không biết gì về DB.
 *
 * <p>WHY record bất biến thay vì đọc service trong layout: layout được dùng cả ở test đơn vị không có Spring, và phần xem
 * trước brand kit cần dựng thư với giá trị CHƯA lưu. Truyền giá trị vào là cách duy nhất làm được cả hai.</p>
 *
 * @param logoWidth chiều rộng hiển thị của logo trong đầu thư, px (ảnh nên rộng gấp đôi để nét trên màn hình retina)
 * @param fontKey   khoá trong {@link #FONTS}; khoá lạ rơi về {@code SYSTEM}
 * @param social    tên mạng xã hội thường ({@code facebook}, {@code linkedin}...) → URL https
 */
public record CrmBrand(String name, String logoUrl, String logoDarkUrl, int logoWidth,
                       String primary, String secondary, String accent, String text, String pageBg, String footerBg,
                       String fontKey, String companyName, String tagline, String legalAddress,
                       String siteUrl, String privacyUrl, Map<String, String> social, String footerText,
                       String signatureStyle) {

    public static final String SIGNATURE_PLAIN = "PLAIN";
    public static final String SIGNATURE_BRANDED = "BRANDED";

    /** Màu dạng {@code #rrggbb}. Chỉ nhận đúng dạng này để giá trị không thể phá thuộc tính style của thư. */
    public static final Pattern HEX = Pattern.compile("^#[0-9a-fA-F]{6}$");

    /**
     * Font an toàn cho thư: chỉ font hệ thống có sẵn trên máy khách. Không dùng web font vì Gmail/Outlook bỏ qua, và không
     * cho nhập tuỳ ý để giá trị không chèn được ký tự phá thuộc tính style.
     */
    public static final Map<String, String> FONTS = fonts();

    /** Mạng xã hội được phép hiện ở chân bản tin, theo thứ tự hiển thị. */
    public static final Map<String, String> SOCIAL_LABELS = socialLabels();

    private static Map<String, String> fonts() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("SYSTEM", "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif");
        m.put("ARIAL", "Arial,Helvetica,sans-serif");
        m.put("VERDANA", "Verdana,Geneva,sans-serif");
        m.put("TREBUCHET", "'Trebuchet MS',Helvetica,sans-serif");
        m.put("TAHOMA", "Tahoma,Geneva,sans-serif");
        m.put("GEORGIA", "Georgia,'Times New Roman',serif");
        m.put("TIMES", "'Times New Roman',Times,serif");
        return java.util.Collections.unmodifiableMap(m);
    }

    private static Map<String, String> socialLabels() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("facebook", "Facebook");
        m.put("linkedin", "LinkedIn");
        m.put("instagram", "Instagram");
        m.put("youtube", "YouTube");
        m.put("tiktok", "TikTok");
        m.put("zalo", "Zalo");
        m.put("x", "X");
        return java.util.Collections.unmodifiableMap(m);
    }

    public String fontStack() {
        return FONTS.getOrDefault(fontKey == null ? "SYSTEM" : fontKey.toUpperCase(Locale.ROOT), FONTS.get("SYSTEM"));
    }

    public boolean brandedSignature() {
        return SIGNATURE_BRANDED.equalsIgnoreCase(signatureStyle);
    }

    /** Nền nhạt của khung mẹo: màu phụ pha 90% trắng. */
    public String secondarySoft() {
        return mixWithWhite(secondary, 0.90);
    }

    /** Nền nhạt của khung sự kiện: màu nhấn pha 90% trắng. */
    public String accentSoft() {
        return mixWithWhite(accent, 0.90);
    }

    /**
     * Màu chữ đặt TRÊN màu nhấn (chữ nút): trắng hoặc xanh đậm tuỳ độ sáng của nền nút, để người dùng chọn màu nhấn nào
     * thì nút vẫn đọc được (tỷ lệ tương phản WCAG cao hơn thì thắng).
     */
    public String onAccent() {
        double lum = luminance(accent);
        double vsWhite = 1.05 / (lum + 0.05);
        double dark = luminance(footerBg);
        double vsDark = (lum + 0.05) / (dark + 0.05);
        return vsWhite >= vsDark ? "#ffffff" : footerBg;
    }

    /** Pha {@code ratio} (0..1) màu trắng vào màu {@code hex}. */
    static String mixWithWhite(String hex, double ratio) {
        int r = channel(hex, 1), g = channel(hex, 3), b = channel(hex, 5);
        return String.format("#%02x%02x%02x", mix(r, ratio), mix(g, ratio), mix(b, ratio));
    }

    private static int mix(int c, double ratio) {
        return (int) Math.round(c + (255 - c) * ratio);
    }

    private static int channel(String hex, int from) {
        return Integer.parseInt(hex.substring(from, from + 2), 16);
    }

    /** Độ sáng tương đối theo WCAG 2.x. */
    static double luminance(String hex) {
        double[] c = {channel(hex, 1) / 255.0, channel(hex, 3) / 255.0, channel(hex, 5) / 255.0};
        for (int i = 0; i < 3; i++) c[i] = c[i] <= 0.03928 ? c[i] / 12.92 : Math.pow((c[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
    }
}
