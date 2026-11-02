package com.moovpark.moovparkbackend.services.crm;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Đổi chữ người nhập ("Vietnam", "Việt Nam", "vn", "UK") về mã nước ISO-2.
 *
 * <p>WHY: phạm vi dữ liệu, chia lead và lịch làm việc đều khoá theo mã nước. Khách có country là chữ tự do thì không
 * khớp vùng của ai và không bao giờ được chia đúng người, nên mã phải được chuẩn hoá ngay lúc ghi.</p>
 *
 * <p>Tên nước lấy từ tên hiển thị của JDK (tiếng Anh và tiếng Việt), thêm vài cách gọi quen thuộc không có trong đó.</p>
 */
public final class CrmCountries {

    private static final Set<String> ISO = Set.of(Locale.getISOCountries());
    private static final Map<String, String> BY_NAME = new HashMap<>();

    static {
        Locale vi = Locale.forLanguageTag("vi");
        for (String cc : ISO) {
            Locale country = Locale.of("", cc);
            BY_NAME.putIfAbsent(CrmText.fold(country.getDisplayCountry(Locale.ENGLISH)), cc);
            BY_NAME.putIfAbsent(CrmText.fold(country.getDisplayCountry(vi)), cc);
        }
        BY_NAME.put("viet nam", "VN");
        BY_NAME.put("vietnam", "VN");
        BY_NAME.put("uk", "GB");
        BY_NAME.put("england", "GB");
        BY_NAME.put("great britain", "GB");
        BY_NAME.put("usa", "US");
        BY_NAME.put("america", "US");
        BY_NAME.put("korea", "KR");
        BY_NAME.put("south korea", "KR");
        BY_NAME.put("russia", "RU");
        BY_NAME.put("laos", "LA");
        BY_NAME.put("burma", "MM");
        BY_NAME.put("uae", "AE");
        BY_NAME.put("czech republic", "CZ");
        BY_NAME.put("holland", "NL");
    }

    private CrmCountries() {
    }

    /** Mã ISO-2 chữ hoa, hoặc null nếu không nhận ra (rỗng, hoặc chữ không phải nước). */
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.length() == 2) {
            String upper = trimmed.toUpperCase(Locale.ROOT);
            if (ISO.contains(upper)) return upper;
            if (upper.equals("UK")) return "GB";
            return null;
        }
        return BY_NAME.get(CrmText.fold(trimmed));
    }

    /**
     * Danh sách nước từ tham số URL: cắt khoảng trắng, chữ hoa, bỏ phần tử rỗng. Rỗng hoặc null thì trả null (= không lọc theo nước):
     * `country=` để trống không được thành bộ lọc "nước rỗng" loại hết mọi dòng. Không kiểm là mã ISO (mã lạ chỉ không khớp dòng nào).
     */
    public static Set<String> parseFilter(Set<String> raw) {
        if (raw == null) return null;
        Set<String> cleaned = new java.util.LinkedHashSet<>();
        for (String c : raw) {
            if (c != null && !c.isBlank()) cleaned.add(c.trim().toUpperCase(Locale.ROOT));
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    /**
     * Như {@link #normalize} nhưng chữ không nhận ra thành nước mặc định. WHY không giữ nguyên chữ lạ: khách có country
     * lạ sẽ không thuộc vùng của ai (ngoài mọi phạm vi) và không chia được; nước mặc định ít nhất để giám đốc thấy và sửa.
     */
    public static String normalizeOrDefault(String raw, String defaultCountry) {
        String cc = normalize(raw);
        return cc != null ? cc : defaultCountry;
    }
}
