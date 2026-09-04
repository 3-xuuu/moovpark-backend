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

    /**
     * ISO 3166-1 alpha-2 country → IANA timezone.
     *
     * GOTCHA nuoc nhieu mui gio (US/RU/AU/CA/BR/MX): chon 1 zone dai dien
     * (thu do/thanh pho lon nhat theo dan so trung tam) — CHUA ho tro business
     * day theo tung bang/tinh. Neu co doi tac o zone khac cua nuoc do, "hom nay"
     * co the lech vai gio — chap nhan duoc vi day la nuoc moi mo, uu tien co
     * con hon khong co (truoc day toan bo group nay bi tinh theo +8 SG, sai
     * nang hon nhieu).
     */
    private static final Map<String, ZoneId> COUNTRY_TO_ZONE = Map.ofEntries(
            Map.entry("VN", ZoneId.of("Asia/Ho_Chi_Minh")),  // UTC+7
            Map.entry("TH", ZoneId.of("Asia/Bangkok")),       // UTC+7
            Map.entry("ID", ZoneId.of("Asia/Jakarta")),       // UTC+7 (WIB — business default)
            Map.entry("SG", ZoneId.of("Asia/Singapore")),     // UTC+8
            Map.entry("MY", ZoneId.of("Asia/Kuala_Lumpur")),  // UTC+8
            Map.entry("PH", ZoneId.of("Asia/Manila")),        // UTC+8
            Map.entry("CN", ZoneId.of("Asia/Shanghai")),      // UTC+8
            Map.entry("HK", ZoneId.of("Asia/Hong_Kong")),     // UTC+8
            Map.entry("TW", ZoneId.of("Asia/Taipei")),        // UTC+8
            // --- Mo rong global ---
            Map.entry("JP", ZoneId.of("Asia/Tokyo")),
            Map.entry("KR", ZoneId.of("Asia/Seoul")),
            Map.entry("IN", ZoneId.of("Asia/Kolkata")),
            Map.entry("US", ZoneId.of("America/New_York")),   // nhieu mui gio, xem GOTCHA
            Map.entry("GB", ZoneId.of("Europe/London")),
            Map.entry("AU", ZoneId.of("Australia/Sydney")),   // nhieu mui gio, xem GOTCHA
            Map.entry("NZ", ZoneId.of("Pacific/Auckland")),
            Map.entry("CA", ZoneId.of("America/Toronto")),    // nhieu mui gio, xem GOTCHA
            Map.entry("CH", ZoneId.of("Europe/Zurich")),
            Map.entry("SE", ZoneId.of("Europe/Stockholm")),
            Map.entry("NO", ZoneId.of("Europe/Oslo")),
            Map.entry("DK", ZoneId.of("Europe/Copenhagen")),
            Map.entry("RU", ZoneId.of("Europe/Moscow")),      // nhieu mui gio, xem GOTCHA
            Map.entry("BR", ZoneId.of("America/Sao_Paulo")),  // nhieu mui gio, xem GOTCHA
            Map.entry("MX", ZoneId.of("America/Mexico_City")),// nhieu mui gio, xem GOTCHA
            Map.entry("AE", ZoneId.of("Asia/Dubai")),
            Map.entry("SA", ZoneId.of("Asia/Riyadh")),
            Map.entry("QA", ZoneId.of("Asia/Qatar")),
            Map.entry("ZA", ZoneId.of("Africa/Johannesburg")),
            Map.entry("EG", ZoneId.of("Africa/Cairo")),
            Map.entry("NG", ZoneId.of("Africa/Lagos")),
            Map.entry("KE", ZoneId.of("Africa/Nairobi")),
            Map.entry("PK", ZoneId.of("Asia/Karachi")),
            Map.entry("BD", ZoneId.of("Asia/Dhaka")),
            Map.entry("LK", ZoneId.of("Asia/Colombo")),
            Map.entry("NP", ZoneId.of("Asia/Kathmandu")),
            // --- Chau Au ngoai Eurozone + Trung Dong (them 2026-09-03) ---
            // PHAI khop dung tap nuoc voi CurrencyResolver.COUNTRY_TO_CURRENCY.
            // Thieu o day = fallback Asia/Singapore (UTC+8) → lech 5-7 gio so
            // gio dia phuong chau Au → "hom nay" cua diem danh/scan sai ngay.
            Map.entry("PL", ZoneId.of("Europe/Warsaw")),
            Map.entry("CZ", ZoneId.of("Europe/Prague")),
            Map.entry("HU", ZoneId.of("Europe/Budapest")),
            Map.entry("RO", ZoneId.of("Europe/Bucharest")),
            Map.entry("BG", ZoneId.of("Europe/Sofia")),
            Map.entry("TR", ZoneId.of("Europe/Istanbul")),
            Map.entry("IL", ZoneId.of("Asia/Jerusalem")),
            Map.entry("UA", ZoneId.of("Europe/Kyiv")),
            Map.entry("IS", ZoneId.of("Atlantic/Reykjavik")),
            // --- Eurozone (CET/CEST, dai dien Paris) ---
            // HR gia nhap Eurozone 01/01/2023 — truoc day thieu han khoi 2 map.
            Map.entry("HR", ZoneId.of("Europe/Zagreb")),
            Map.entry("AT", ZoneId.of("Europe/Paris")), Map.entry("BE", ZoneId.of("Europe/Paris")),
            Map.entry("CY", ZoneId.of("Asia/Nicosia")), Map.entry("EE", ZoneId.of("Europe/Tallinn")),
            Map.entry("FI", ZoneId.of("Europe/Helsinki")), Map.entry("FR", ZoneId.of("Europe/Paris")),
            Map.entry("DE", ZoneId.of("Europe/Paris")), Map.entry("GR", ZoneId.of("Europe/Athens")),
            Map.entry("IE", ZoneId.of("Europe/Dublin")), Map.entry("IT", ZoneId.of("Europe/Paris")),
            Map.entry("LV", ZoneId.of("Europe/Riga")), Map.entry("LT", ZoneId.of("Europe/Vilnius")),
            Map.entry("LU", ZoneId.of("Europe/Paris")), Map.entry("MT", ZoneId.of("Europe/Paris")),
            Map.entry("NL", ZoneId.of("Europe/Paris")), Map.entry("PT", ZoneId.of("Europe/Lisbon")),
            Map.entry("SK", ZoneId.of("Europe/Paris")), Map.entry("SI", ZoneId.of("Europe/Paris")),
            Map.entry("ES", ZoneId.of("Europe/Paris")), Map.entry("MC", ZoneId.of("Europe/Monaco")),
            // --- My Latinh (them cung dot mo ngon ngu "es") ---
            // GOTCHA giong MX: AR/CL/BR co nhieu mui gio, lay mui gio thu do vi day la
            // noi dat tru so doi tac. Chenh lech noi bo <=1h, khong doi business day.
            Map.entry("AR", ZoneId.of("America/Argentina/Buenos_Aires")),
            Map.entry("BO", ZoneId.of("America/La_Paz")),
            Map.entry("CL", ZoneId.of("America/Santiago")),
            Map.entry("CO", ZoneId.of("America/Bogota")),
            Map.entry("CR", ZoneId.of("America/Costa_Rica")),
            Map.entry("DO", ZoneId.of("America/Santo_Domingo")),
            Map.entry("EC", ZoneId.of("America/Guayaquil")),
            Map.entry("GT", ZoneId.of("America/Guatemala")),
            Map.entry("HN", ZoneId.of("America/Tegucigalpa")),
            Map.entry("NI", ZoneId.of("America/Managua")),
            Map.entry("PA", ZoneId.of("America/Panama")),
            Map.entry("PE", ZoneId.of("America/Lima")),
            Map.entry("PR", ZoneId.of("America/Puerto_Rico")),
            Map.entry("PY", ZoneId.of("America/Asuncion")),
            Map.entry("SV", ZoneId.of("America/El_Salvador")),
            Map.entry("UY", ZoneId.of("America/Montevideo")),
            // --- Chau Phi noi tieng Phap (them cung dot mo ngon ngu "fr") ---
            Map.entry("BF", ZoneId.of("Africa/Ouagadougou")),
            Map.entry("BJ", ZoneId.of("Africa/Porto-Novo")),
            Map.entry("CG", ZoneId.of("Africa/Brazzaville")),
            Map.entry("CI", ZoneId.of("Africa/Abidjan")),
            Map.entry("CM", ZoneId.of("Africa/Douala")),
            Map.entry("GA", ZoneId.of("Africa/Libreville")),
            Map.entry("GN", ZoneId.of("Africa/Conakry")),
            Map.entry("MA", ZoneId.of("Africa/Casablanca")),
            Map.entry("MG", ZoneId.of("Indian/Antananarivo")),
            Map.entry("ML", ZoneId.of("Africa/Bamako")),
            Map.entry("NE", ZoneId.of("Africa/Niamey")),
            Map.entry("SN", ZoneId.of("Africa/Dakar")),
            Map.entry("TD", ZoneId.of("Africa/Ndjamena")),
            Map.entry("TG", ZoneId.of("Africa/Lome"))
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
