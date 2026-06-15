package com.moovpark.moovparkbackend.utils;

import java.time.ZoneId;
import java.util.Map;

/**
 * TimeZoneResolver — single source of truth cho mapping Country → ZoneId.
 *
 * WHY can map nay?
 *   → Moovpark la brand global (SG, VN, CN, dong nam a...). "Hom nay" cua mot
 *     business day phai tinh theo MUI GIO cua partner, KHONG phai mui gio server
 *     (server chay UTC). Truoc day code hardcode `+7` (gio VN) cho moi noi →
 *     SAI cho Singapore / Trung Quoc / Malaysia (UTC+8): scan luc dau ngay local
 *     bi dem nham sang ngay hom truoc → count check-in khong nhay.
 *
 * WHY utility class thay vi enum (mirror CurrencyResolver / LanguageResolver)?
 *   → Country code la ISO 3166-1 alpha-2; ZoneId la IANA tz. Map don gian, de
 *     mo rong khi vao thi truong moi. Doi 1 ben khong anh huong logic khac.
 *
 * WHY default Asia/Singapore (UTC+8)?
 *   → Mirror CurrencyResolver (default SGD). Singapore la market chinh ngoai VN;
 *     partner legacy chua set country → fallback +8 an toan cho HQ SG.
 */
public final class TimeZoneResolver {

    private TimeZoneResolver() {}

    /** ISO 3166-1 alpha-2 country → IANA timezone. */
    private static final Map<String, ZoneId> COUNTRY_TO_ZONE = Map.ofEntries(
            Map.entry("VN", ZoneId.of("Asia/Ho_Chi_Minh")),  // UTC+7
            Map.entry("TH", ZoneId.of("Asia/Bangkok")),       // UTC+7
            Map.entry("ID", ZoneId.of("Asia/Jakarta")),       // UTC+7 (WIB — business default)
            Map.entry("SG", ZoneId.of("Asia/Singapore")),     // UTC+8
            Map.entry("MY", ZoneId.of("Asia/Kuala_Lumpur")),  // UTC+8
            Map.entry("PH", ZoneId.of("Asia/Manila")),        // UTC+8
            Map.entry("CN", ZoneId.of("Asia/Shanghai")),      // UTC+8
            Map.entry("HK", ZoneId.of("Asia/Hong_Kong")),     // UTC+8
            Map.entry("TW", ZoneId.of("Asia/Taipei"))         // UTC+8
    );

    /** Mac dinh khi country null / khong nam trong map. */
    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Singapore");

    /**
     * Resolve timezone tu country code.
     *
     * @param countryCode ISO 3166-1 alpha-2 (e.g. "VN", "SG"). Null-safe.
     * @return ZoneId (default Asia/Singapore).
     */
    public static ZoneId fromCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return DEFAULT_ZONE;
        return COUNTRY_TO_ZONE.getOrDefault(countryCode.trim().toUpperCase(), DEFAULT_ZONE);
    }
}
