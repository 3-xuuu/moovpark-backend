package com.moovpark.moovparkbackend.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * LanguageResolver — single source of truth cho mapping Country → Source Language.
 *
 * <p><b>WHY tach rieng (khong nhet vao CurrencyResolver)?</b> Country quyet dinh 2 thu
 * doc lap: tien te (CurrencyResolver) va ngon ngu nguon (cai nay). Tach giup moi cai 1
 * trach nhiem (SRP), de mo rong rieng.</p>
 *
 * <p><b>WHY can map nay?</b> sourceLang = ngon ngu GOC partner nhap noi dung
 * (slogan/introduction/FAQ...). Pipeline dich (TranslationListener) dich TU sourceLang
 * sang cac lang khac. Neu Center Singapore bi set sourceLang="vi" (default cu) → noi
 * dung tieng Anh bi coi la tieng Viet → ban dich sang lang khac sai hoan toan. Phai
 * derive sourceLang theo country ngay luc tao account.</p>
 *
 * <h2>Bang du lieu nam trong JSON, khong con hardcode trong Java</h2>
 *
 * <p>Bang doc tu classpath {@code i18n/country-locale.json}. Ban SONG SINH giong het
 * nam o FE: {@code moovpark-web/src/libs/i18n/country-locale.json}.</p>
 *
 * <p><b>WHY JSON thay vi {@code Map.ofEntries} nhu truoc?</b> Bang nay bat buoc phai
 * khop giua BE va FE — FE can derive locale ngay tai edge/SSR nen khong the goi API,
 * buoc phai giu ban sao. Truoc day ca hai ben deu la CODE (Java Map vs TypeScript
 * Record): khac cu phap, khac thu tu, khong the doi chieu bang may, va chi duoc bao ve
 * bang mot dong comment "MIRROR — doi 1 ben phai doi ben kia". Ha xuong thanh DU LIEU
 * thi hai ban tro thanh hai file JSON so sanh duoc bang script
 * ({@code npm run verify:i18n-country-locale} ben FE), va moi ben khong con duong
 * lech khoi JSON cua chinh no.</p>
 *
 * <p><b>WHY doc luc static init, khong phai Spring bean?</b> Lop nay duoc goi tu ca
 * ngu canh khong co Spring context (test thuan, util static). Bien thanh bean se buoc
 * moi call-site phai inject. Doc 1 file nho luc nap lop la du, va sai sot (thieu file,
 * JSON hong, lang la) lam app CHET NGAY luc khoi dong thay vi am tham tra ve "en" cho
 * moi partner.</p>
 */
public final class LanguageResolver {

    private LanguageResolver() {}

    private static final String RESOURCE = "i18n/country-locale.json";

    /**
     * Toan bo ma ISO 3166-1 alpha-2 hop le (JDK tu bien dich, ~250 nuoc).
     *
     * <p>Khai TRUOC static block ben duoi la BAT BUOC: static initializer chay theo
     * dung thu tu van ban, block do doc {@code VALID_ISO_COUNTRIES} de validate ma
     * nuoc trong JSON — de o duoi thi luc do no con null → NPE luc nap lop.</p>
     */
    private static final Set<String> VALID_ISO_COUNTRIES = Set.of(Locale.getISOCountries());

    /** ISO 3166-1 alpha-2 country → BCP-47-ish locale code dung trong he thong i18n. */
    private static final Map<String, String> COUNTRY_TO_LANG;

    /** Toan bo lang GIAO DIEN — FE co dictionary cho tung cai. */
    private static final List<String> SUPPORTED_LANGS;

    /**
     * Lang ma pipeline dich NOI DUNG TENANT (slogan/FAQ/blog...) sinh ra.
     *
     * <p><b>WHY tach khoi {@link #SUPPORTED_LANGS}?</b> Hai thu nay khac nhau va co
     * quyen lech nhau: mo giao dien mot ngon ngu chi ton cong dich file dictionary
     * (mot lan, tinh), con bat dich noi dung tenant la ton Azure Translator THEO LUOT
     * moi lan tenant luu bai, cong them 1 row translation_reviews cho moi field moi
     * ngon ngu. Gop chung thi vua mo giao dien tieng Phap la lap tuc phat sinh chi phi
     * dich cho toan bo tenant dang hoat dong, ke ca khi chua co tenant Phap ngu nao.</p>
     *
     * <p>Bat sau: them lang vao {@code contentTranslationLangs} trong JSON. Noi dung
     * CU van rong o lang moi cho toi khi duoc luu lai — can backfill rieng neu muon.</p>
     */
    private static final List<String> CONTENT_TRANSLATION_LANGS;

    /** Mac dinh khi country null / khong nam trong map — mirror FE localeFromCountry. */
    public static final String DEFAULT_LANG;

    static {
        JsonNode root = readResource();

        List<String> langs = new ArrayList<>();
        for (JsonNode lang : requireField(root, "supportedLangs")) {
            langs.add(lang.asText());
        }
        if (langs.isEmpty()) {
            throw new IllegalStateException(RESOURCE + ": supportedLangs rong");
        }
        SUPPORTED_LANGS = List.copyOf(langs);

        List<String> contentLangs = new ArrayList<>();
        for (JsonNode lang : requireField(root, "contentTranslationLangs")) {
            String l = lang.asText();
            if (!SUPPORTED_LANGS.contains(l)) {
                throw new IllegalStateException(
                        RESOURCE + ": contentTranslationLangs chua \"" + l + "\" ngoai supportedLangs " + SUPPORTED_LANGS
                        + " — khong the dich noi dung sang ngon ngu ma giao dien khong co dictionary.");
            }
            contentLangs.add(l);
        }
        if (contentLangs.isEmpty()) {
            throw new IllegalStateException(RESOURCE + ": contentTranslationLangs rong");
        }
        CONTENT_TRANSLATION_LANGS = List.copyOf(contentLangs);

        DEFAULT_LANG = requireField(root, "defaultLang").asText();
        if (!SUPPORTED_LANGS.contains(DEFAULT_LANG)) {
            throw new IllegalStateException(
                    RESOURCE + ": defaultLang \"" + DEFAULT_LANG + "\" khong nam trong supportedLangs " + SUPPORTED_LANGS);
        }

        Map<String, String> map = new HashMap<>();
        JsonNode countryToLang = requireField(root, "countryToLang");
        for (Iterator<String> it = countryToLang.fieldNames(); it.hasNext(); ) {
            String country = it.next();
            String lang = countryToLang.get(country).asText();
            // Fail fast: mot ma nuoc go nham ("UK" thay vi "GB") hoac mot lang chua co
            // dictionary se im lang rot ve DEFAULT_LANG neu khong chan o day.
            if (!VALID_ISO_COUNTRIES.contains(country)) {
                throw new IllegalStateException(RESOURCE + ": \"" + country + "\" khong phai ma ISO 3166-1 alpha-2");
            }
            if (!SUPPORTED_LANGS.contains(lang)) {
                throw new IllegalStateException(
                        RESOURCE + ": country " + country + " tro toi lang \"" + lang + "\" ngoai supportedLangs " + SUPPORTED_LANGS);
            }
            map.put(country, lang);
        }
        COUNTRY_TO_LANG = Collections.unmodifiableMap(map);
    }

    private static JsonNode readResource() {
        try (InputStream in = LanguageResolver.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Khong tim thay classpath resource " + RESOURCE);
            }
            return new ObjectMapper().readTree(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Khong doc duoc " + RESOURCE, e);
        }
    }

    private static JsonNode requireField(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            throw new IllegalStateException(RESOURCE + ": thieu truong \"" + field + "\"");
        }
        return node;
    }

    /**
     * Resolve source language tu country code.
     *
     * @param countryCode ISO 3166-1 alpha-2 (e.g. "VN", "SG"). Null-safe.
     * @return locale code (vi/en/id/ms/th/zh). Default {@link #DEFAULT_LANG}.
     */
    public static String fromCountry(String countryCode) {
        if (countryCode == null || countryCode.isBlank()) return DEFAULT_LANG;
        return COUNTRY_TO_LANG.getOrDefault(countryCode.trim().toUpperCase(), DEFAULT_LANG);
    }

    /** Moi lang GIAO DIEN co dictionary phia FE, theo thu tu khai bao trong JSON. */
    public static List<String> supportedLangs() {
        return SUPPORTED_LANGS;
    }

    /**
     * Lang ma pipeline dich noi dung tenant sinh ra — xem {@link #CONTENT_TRANSLATION_LANGS}.
     *
     * <p>TranslationListener lay danh sach TU DAY thay vi tu khai lai, nen bat/tat mot
     * ngon ngu cho noi dung tenant la sua JSON, khong phai sua code.</p>
     */
    public static List<String> contentTranslationLangs() {
        return CONTENT_TRANSLATION_LANGS;
    }

    /** @return true neu {@code lang} nam trong danh sach ngon ngu he thong ho tro. */
    public static boolean isSupportedLang(String lang) {
        return lang != null && SUPPORTED_LANGS.contains(lang.trim().toLowerCase());
    }

    /** Ban chi doc cua bang country → lang. Dung cho test doi chieu / debug. */
    public static Map<String, String> countryToLang() {
        return COUNTRY_TO_LANG;
    }

    /**
     * @return true neu countryCode la ISO 3166-1 alpha-2 hop le.
     *   Dung de whitelist input o endpoint ghi truong `country` (vd
     *   AdminInvestmentController#updateCountry) — chan chuoi tuy y tu client,
     *   KHONG con gioi han 8 nuoc DNA nhu truoc (Moovpark da mo global). Rieng
     *   ngon ngu ({@link #fromCountry}) van chi map 8 nuoc do — nuoc ngoai
     *   danh sach do van hop le, chi fallback "en".
     */
    public static boolean isSupported(String countryCode) {
        return countryCode != null && VALID_ISO_COUNTRIES.contains(countryCode.trim().toUpperCase());
    }
}
