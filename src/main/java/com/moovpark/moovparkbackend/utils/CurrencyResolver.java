package com.moovpark.moovparkbackend.utils;

import java.util.Map;
import java.util.Set;

/**
 * CurrencyResolver — single source of truth cho mapping Country → Currency.
 *
 * WHY utility class thay vì enum?
 *   → Country code là ISO 3166-1 alpha-2 (2 ký tự), currency là ISO 4217 (3 ký tự).
 *     Enum phình nhanh khi thêm quốc gia, utility class + Map đơn giản hơn
 *     và dễ mở rộng khi Moovpark expand sang nước mới.
 *
 * WHY default SGD?
 *   → Singapore là market chính ngoài Việt Nam. Nếu partner chưa set country
 *     (legacy data), fallback SGD an toàn hơn USD vì platform không operate ở Mỹ.
 */
public final class CurrencyResolver {

    private CurrencyResolver() {}

    /**
     * Map ISO country code → ISO currency code.
     * Mở rộng: thêm entry mới khi Moovpark vào thêm thị trường.
     */
    private static final Map<String, String> COUNTRY_TO_CURRENCY = Map.of(
            "VN", "VND",
            "SG", "SGD",
            "MY", "MYR",
            "TH", "THB",
            "ID", "IDR",
            "PH", "PHP"
    );

    /** Tập hợp currency codes hợp lệ — derive từ COUNTRY_TO_CURRENCY values. */
    public static final Set<String> SUPPORTED_CURRENCIES = Set.copyOf(COUNTRY_TO_CURRENCY.values());

    /**
     * Resolve currency từ country code.
     *
     * @param countryCode ISO 3166-1 alpha-2 (e.g. "VN", "SG"). Null-safe.
     * @return ISO 4217 currency code (e.g. "VND", "SGD"). Default "SGD".
     */
    public static String fromCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return "SGD";
        return COUNTRY_TO_CURRENCY.getOrDefault(countryCode.trim().toUpperCase(), "SGD");
    }

    /**
     * Kiểm tra country code có hợp lệ (nằm trong danh sách supported) hay không.
     */
    public static boolean isSupportedCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return false;
        return COUNTRY_TO_CURRENCY.containsKey(countryCode.trim().toUpperCase());
    }

    /**
     * Quick check: có phải Việt Nam không?
     * Dùng cho payment gateway routing (VNPay vs Stripe).
     */
    public static boolean isVietnam(String countryCode) {
        return countryCode != null && "VN".equalsIgnoreCase(countryCode.trim());
    }

    /**
     * Số đơn vị nhỏ nhất trong 1 đơn vị chính của currency.
     *
     * <p><b>VND = 1</b> (không có hào trong thực tế) — 2.400.000 lưu là 2400000.
     * <b>SGD/MYR/THB/PHP = 100</b> — S$120 lưu là 12000 cents.
     * <b>IDR = 1</b> — rupiah không dùng sen từ lâu.</p>
     *
     * <p><b>WHY cần hàm này:</b> hệ thống có 2 quy ước lưu tiền song song —
     * subscription/hoa hồng affiliate lưu ĐƠN VỊ NHỎ NHẤT (plan_pricing dùng cột
     * {@code base_price_sgd_cents}), còn phí nền tảng/học phí/MoovPass lưu ĐƠN VỊ
     * CHÍNH (MoovPass S$3 → phí S$0.15). Cộng thẳng 2 nhóm với nhau sai 100 lần
     * cho SGD. Mọi báo cáo trộn 2 nhóm PHẢI quy đổi qua đây trước.</p>
     */
    public static int minorUnitsPerMajor(String currencyCode) {
        if (currencyCode == null) return 1;
        return switch (currencyCode.trim().toUpperCase()) {
            case "SGD", "MYR", "THB", "PHP" -> 100;
            default -> 1; // VND, IDR
        };
    }

    /** Quy đổi số tiền lưu ở đơn vị nhỏ nhất về đơn vị chính (S$12000 cents → 120.00). */
    public static java.math.BigDecimal minorToMajor(long minorAmount, String currencyCode) {
        int factor = minorUnitsPerMajor(currencyCode);
        return factor == 1
                ? java.math.BigDecimal.valueOf(minorAmount)
                : java.math.BigDecimal.valueOf(minorAmount)
                        .divide(java.math.BigDecimal.valueOf(factor), 2, java.math.RoundingMode.HALF_UP);
    }

    /**
     * Quy đổi số tiền lưu ở đơn vị chính về đơn vị nhỏ nhất (S$120 → 12000 cents).
     * Chiều ngược lại minorToMajor — dùng khi 1 số tiền vốn ở đơn vị chính (vd
     * royalty_periods.fee_amount) cần ghi vào cột theo quy ước đơn vị nhỏ nhất
     * (vd affiliate_commissions.commission_amount, cùng quy ước với SaaS invoice).
     */
    public static long majorToMinor(long majorAmount, String currencyCode) {
        return majorAmount * minorUnitsPerMajor(currencyCode);
    }
}
