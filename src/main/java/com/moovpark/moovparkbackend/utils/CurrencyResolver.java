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
}
