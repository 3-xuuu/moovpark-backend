package com.moovpark.moovparkbackend.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Chuẩn hoá số điện thoại về dạng E.164 (chỉ chữ số, không dấu "+"), ví dụ
 * {@code "0901 234 567"} + VN → {@code "84901234567"}.
 *
 * <p>WHY cần class này khi đã có {@link PhoneBlindIndex#normalize}? Blind index chỉ
 * giữ chữ số → {@code 0901234567} và {@code +84901234567} ra 2 hash khác nhau. Dedupe
 * phụ huynh theo SĐT (import Excel, convert lead) và username đăng nhập bằng SĐT
 * cần MỘT dạng chuẩn duy nhất. Không đụng PhoneBlindIndex để không phá backfill cũ.
 *
 * <p>WHY không dùng libphonenumber: chỉ phục vụ ~15 nước MoovPark bán, quy tắc
 * "bỏ trunk 0 + gắn mã nước" là đủ; thêm 2MB metadata cho 1 việc nhỏ không đáng.
 *
 * <p>Thuần hàm, không state → gọi static, test không cần Spring.
 */
public final class PhoneCanonicalizer {
    private PhoneCanonicalizer() {}

    /** ISO alpha-2 → mã quốc gia. Cùng tập nước với TimeZoneResolver/LanguageResolver. */
    private static final Map<String, String> DIAL = Map.ofEntries(
            Map.entry("VN", "84"), Map.entry("TH", "66"), Map.entry("ID", "62"),
            Map.entry("SG", "65"), Map.entry("MY", "60"), Map.entry("PH", "63"),
            Map.entry("CN", "86"), Map.entry("HK", "852"), Map.entry("TW", "886"),
            Map.entry("JP", "81"), Map.entry("KR", "82"), Map.entry("IN", "91"),
            Map.entry("AU", "61"), Map.entry("US", "1"), Map.entry("GB", "44"));

    /** Nước có "trunk prefix 0" (số nội địa bắt đầu bằng 0, bỏ đi khi quay quốc tế). */
    private static final Set<String> TRUNK_ZERO = Set.of(
            "VN", "TH", "ID", "MY", "PH", "CN", "TW", "JP", "KR", "IN", "AU", "GB");

    private static final String DEFAULT_COUNTRY = "VN";
    private static final int MIN_DIGITS = 8;
    private static final int MAX_DIGITS = 15;

    /**
     * Chuẩn hoá về E.164 (digits only). Trả {@code Optional.empty()} nếu không phải số
     * điện thoại hợp lý (quá ngắn/dài, không có chữ số).
     *
     * <p>Quy tắc theo thứ tự:
     * <ol>
     *   <li>{@code +...} hoặc {@code 00...} → đã quốc tế, chỉ bỏ tiền tố.</li>
     *   <li>Bắt đầu bằng 0 → bỏ trunk 0, gắn mã nước.</li>
     *   <li>Bắt đầu bằng đúng mã nước và độ dài khớp số quốc tế → coi là quốc tế
     *       (người gõ {@code 84901234567} không dấu +).</li>
     *   <li>Còn lại (vd VN mất số 0 đầu do Excel ép số, SG không có trunk) → gắn mã nước.</li>
     * </ol>
     */
    public static Optional<String> toE164(String raw, String countryCode) {
        if (raw == null) return Optional.empty();
        String s = raw.trim();
        if (s.isEmpty()) return Optional.empty();

        boolean international = s.startsWith("+") || s.startsWith("00");
        String digits = s.replaceAll("[^0-9]", "");
        if (international && s.startsWith("00")) digits = digits.substring(2);
        if (digits.isEmpty()) return Optional.empty();

        String dial = DIAL.getOrDefault(normCountry(countryCode), DIAL.get(DEFAULT_COUNTRY));
        String result;
        if (international) {
            result = digits;
        } else if (digits.startsWith("0")) {
            result = dial + digits.replaceFirst("^0+", "");
        } else if (digits.startsWith(dial) && digits.length() >= dial.length() + MIN_DIGITS) {
            result = digits;
        } else {
            result = dial + digits;
        }
        return (result.length() < MIN_DIGITS || result.length() > MAX_DIGITS)
                ? Optional.empty()
                : Optional.of(result);
    }

    /** Dạng hiển thị nội địa: {@code 84901234567} + VN → {@code 0901234567}; nước không trunk 0 → giữ số sau mã nước. */
    public static String toLocalDisplay(String e164, String countryCode) {
        if (e164 == null) return null;
        String cc = normCountry(countryCode);
        String dial = DIAL.get(cc);
        if (dial == null || !e164.startsWith(dial)) return e164;
        String national = e164.substring(dial.length());
        return TRUNK_ZERO.contains(cc) ? "0" + national : national;
    }

    /** Chuỗi "nhìn giống SĐT": ≥8 chữ số và không có ký tự chữ (loại trừ email/username). */
    public static boolean looksLikePhone(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.isEmpty() || s.contains("@")) return false;
        if (!s.matches("[+0-9()\\s.\\-]+")) return false;
        long digits = s.chars().filter(Character::isDigit).count();
        return digits >= MIN_DIGITS && digits <= MAX_DIGITS;
    }

    /**
     * Các username E.164 có thể ứng với chuỗi người dùng gõ lúc đăng nhập (không biết
     * nước). Thứ tự = thứ tự thử: quốc tế tường minh → VN (thị trường chính) → các nước
     * còn lại. Tối đa {@code DIAL.size()} phần tử, chỉ dùng ở nhánh fallback login.
     */
    public static List<String> loginCandidates(String raw) {
        if (!looksLikePhone(raw)) return List.of();
        String s = raw.trim();
        Set<String> out = new LinkedHashSet<>();
        if (s.startsWith("+") || s.startsWith("00")) {
            toE164(s, DEFAULT_COUNTRY).ifPresent(out::add);
            return new ArrayList<>(out);
        }
        toE164(s, DEFAULT_COUNTRY).ifPresent(out::add);
        for (String cc : DIAL.keySet()) {
            if (cc.equals(DEFAULT_COUNTRY)) continue;
            toE164(s, cc).ifPresent(out::add);
        }
        return new ArrayList<>(out);
    }

    private static String normCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return DEFAULT_COUNTRY;
        String cc = countryCode.trim().toUpperCase();
        return DIAL.containsKey(cc) ? cc : DEFAULT_COUNTRY;
    }
}
