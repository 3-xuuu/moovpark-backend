package com.moovpark.moovparkbackend.utils;

import java.util.Map;

/**
 * LanguageResolver — single source of truth cho mapping Country → Source Language.
 *
 * WHY tach rieng (khong nhet vao CurrencyResolver)?
 *   → Country quyet dinh 2 thu doc lap: tien te (CurrencyResolver) va ngon ngu
 *     nguon (cai nay). Tach giup moi cai 1 trach nhiem (SRP), de mo rong rieng.
 *
 * WHY can map nay?
 *   → sourceLang = ngon ngu GOC partner nhap noi dung (slogan/introduction/FAQ...).
 *     Pipeline dich (TranslationListener) dich TU sourceLang sang cac lang khac.
 *     Neu Center Singapore bi set sourceLang="vi" (default cu) → noi dung tieng Anh
 *     bi coi la tieng Viet → ban dich sang lang khac sai hoan toan. Phai derive
 *     sourceLang theo country ngay luc tao account.
 *
 * MIRROR: dong bo voi FE `country.utils.ts` COUNTRY_LOCALE_MAP / localeFromCountry.
 *   Doi 1 ben PHAI doi ben kia.
 *
 * WHY default "en" cho country la / khong map?
 *   → Brand quoc te. Cac thi truong ngoai 6 nuoc target → tieng Anh la mac dinh
 *     an toan nhat (giong FE). Chi VN moi mac dinh "vi".
 */
public final class LanguageResolver {

    private LanguageResolver() {}

    /** ISO 3166-1 alpha-2 country → BCP-47-ish locale code dung trong he thong i18n. */
    private static final Map<String, String> COUNTRY_TO_LANG = Map.ofEntries(
            Map.entry("VN", "vi"),
            Map.entry("SG", "en"),
            Map.entry("ID", "id"),
            Map.entry("MY", "ms"),
            Map.entry("TH", "th"),
            Map.entry("CN", "zh"),
            Map.entry("HK", "zh"),
            Map.entry("TW", "zh")
    );

    /** Mac dinh khi country null / khong nam trong map — mirror FE localeFromCountry. */
    public static final String DEFAULT_LANG = "en";

    /**
     * Resolve source language tu country code.
     *
     * @param countryCode ISO 3166-1 alpha-2 (e.g. "VN", "SG"). Null-safe.
     * @return locale code (vi/en/id/ms/th/zh). Default "en".
     */
    public static String fromCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return DEFAULT_LANG;
        return COUNTRY_TO_LANG.getOrDefault(countryCode.trim().toUpperCase(), DEFAULT_LANG);
    }

    /**
     * @return true nếu countryCode nằm trong danh sách 8 nước hệ thống hỗ trợ.
     *   Dùng để whitelist input ở mọi endpoint ghi `country` — cột này lái cả
     *   phân quyền (InvestmentAccessGuard/SalesAssignmentService) lẫn ngôn ngữ mail,
     *   không nhận chuỗi tuỳ ý từ client.
     */
    public static boolean isSupported(String countryCode) {
        return countryCode != null && COUNTRY_TO_LANG.containsKey(countryCode.trim().toUpperCase());
    }
}
