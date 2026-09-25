package com.moovpark.moovparkbackend.utils;

import java.util.List;
import java.util.Map;

/**
 * Helper static — pick noi dung dich theo target lang voi fallback chain.
 *
 * WHY tach utility class?
 *   → Logic pick lang dung o nhieu noi (TenantService, EventService, ...).
 *     Tap trung 1 cho de doi rule fallback (vd: them 1 lang moi) khong sweep
 *     toan repo.
 *
 * WHY khong dung Optional?
 *   → Kha nang null + empty + map khong co key xay ra cung luc. If-chain
 *     thang giup grep dieu kien fallback ro hon.
 */
public final class LocalizationHelper {

    private LocalizationHelper() {}

    /**
     * Lang code chuan FE truyen vao qua Accept-Language hoac ?lang=.
     *
     * WHY doc tu LanguageResolver thay vi hardcode?
     *   → Ban hardcode cu ket lai o 6 lang: mo "fr"/"es" trong country-locale.json
     *     nhung quen list nay → ?lang=fr bi coi la khong hop le va roi ve "vi".
     *     Giu 1 nguon chan ly duy nhat de khong lech nua.
     */
    public static final List<String> SUPPORTED_LANGS = LanguageResolver.supportedLangs();

    /**
     * Default khi caller khong khai bao → tieng Anh (brand quoc te), khop
     * {@code defaultLang} trong country-locale.json va FE DEFAULT_LOCALE.
     * KHONG bao gio fallback ve "vi": user SG/TH/... khong doc duoc tieng Viet.
     */
    public static final String DEFAULT_LANG = LanguageResolver.DEFAULT_LANG;

    /**
     * Pick translated text theo fallback chain:
     *   0. sourceText rong             → tra luon rong (noi dung DA BI XOA)
     *   1. i18n.get(targetLang)         → translated text
     *   2. i18n.get(sourceLang)         → khi targetLang chua dich xong (Azure async)
     *   3. sourceText (raw field)       → cuoi cung
     *
     * @param i18n         map cache dich (co the null/empty)
     * @param sourceText   noi dung goc (raw field tren entity)
     * @param targetLang   lang client mong muon
     * @param sourceLang   lang code cua sourceText (default {@link #DEFAULT_LANG} neu null)
     */
    public static String pick(Map<String, String> i18n, String sourceText,
                              String targetLang, String sourceLang) {
        // WHY chan som khi raw rong?
        //   → Ban dich SINH RA tu raw, nen raw rong nghia la admin vua XOA noi dung do.
        //     Neu van tra i18n cu thi field khong bao gio xoa duoc: cot i18n giu ban dich
        //     cu vinh vien va trang public tiep tuc hien no. Loi nay lo ro nhat o
        //     Announcement bar (top bar) — xoa text ma dai thong bao van nam tren dau trang,
        //     vi TenantTopBar chi an khi text rong.
        //   → Khong the sua bang cach "chi khong lay i18n khi tenant vua xoa": response
        //     public khong biet lich su, no chi thay raw + i18n. Raw la nguon chan ly.
        if (sourceText == null || sourceText.isBlank()) return sourceText;

        String tl = (targetLang == null || targetLang.isBlank()) ? DEFAULT_LANG : targetLang.toLowerCase();
        String sl = (sourceLang == null || sourceLang.isBlank()) ? DEFAULT_LANG : sourceLang.toLowerCase();

        if (i18n != null && !i18n.isEmpty()) {
            String hit = i18n.get(tl);
            if (hit != null && !hit.isBlank()) return hit;

            // sourceLang fallback chi co y nghia khi target != source
            if (!tl.equals(sl)) {
                String src = i18n.get(sl);
                if (src != null && !src.isBlank()) return src;
            }
        }
        return sourceText;
    }

    /**
     * Resolve lang code tu Accept-Language header → 1 trong SUPPORTED_LANGS hoac DEFAULT.
     *
     * WHY khong dung Locale.LanguageRange?
     *   → Quality value (q=0.9) khong can voi Moovpark — FE chu dong gan cookie
     *     NEXT_LOCALE → header dang "vi" / "en" thuan. Parser don gian, tranh
     *     Locale fallback toi en_US khong mong muon.
     */
    public static String resolveLang(String acceptLanguageHeader) {
        if (acceptLanguageHeader == null || acceptLanguageHeader.isBlank()) return DEFAULT_LANG;
        // Lay segment dau (vd: "vi-VN,vi;q=0.9,en-US;q=0.8" → "vi-VN")
        String first = acceptLanguageHeader.split(",")[0].trim().toLowerCase();
        // Cat region neu co (vi-VN → vi)
        String base = first.split("-")[0];
        return SUPPORTED_LANGS.contains(base) ? base : DEFAULT_LANG;
    }

    /**
     * Chuan hoa 1 lang code THUAN (vd query ?lang=vi) → 1 trong SUPPORTED_LANGS hoac DEFAULT.
     *
     * WHY tach khoi resolveLang(header)?
     *   → resolveLang nhan chuoi Accept-Language phuc tap (co q-value, nhieu segment).
     *     Day chi nhan 1 code don do FE chu dong gan (?lang=). Tach ra de y dinh ro rang,
     *     tranh hieu nham dau vao. Van cat region (vi-VN → vi) cho an toan.
     */
    public static String resolveLangCode(String langCode) {
        if (langCode == null || langCode.isBlank()) return DEFAULT_LANG;
        String base = langCode.trim().toLowerCase().split("-")[0];
        return SUPPORTED_LANGS.contains(base) ? base : DEFAULT_LANG;
    }
}
