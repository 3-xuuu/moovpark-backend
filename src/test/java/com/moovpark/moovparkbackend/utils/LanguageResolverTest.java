package com.moovpark.moovparkbackend.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Neo hanh vi cua {@link LanguageResolver} vao dung file du lieu ma no doc, va neo
 * pipeline dich vao cung file do.
 *
 * <p><b>Vi sao can?</b> Bang country→lang bat buoc ton tai HAI BAN (BE + FE), vi FE
 * phai derive locale ngay tai edge/SSR nen khong the goi API. Ban song sinh nam o
 * {@code moovpark-web/src/libs/i18n/country-locale.json}; doi chieu hai file la viec
 * cua script {@code npm run verify:i18n-country-locale} ben FE (chay duoc khi ca hai
 * repo checkout canh nhau). Test nay lo phan trong pham vi repo BE: code khong duoc
 * lech khoi JSON cua chinh no, va JSON phai tu nhat quan.</p>
 */
class LanguageResolverTest {

    private static final String RESOURCE = "i18n/country-locale.json";

    private static JsonNode json() {
        try (InputStream in = LanguageResolverTest.class.getClassLoader().getResourceAsStream(RESOURCE)) {
            assertNotNull(in, "Thieu classpath resource " + RESOURCE);
            return new ObjectMapper().readTree(in);
        } catch (java.io.IOException e) {
            throw new AssertionError("Khong doc duoc " + RESOURCE, e);
        }
    }

    @Test
    void resolverTraVeDungLangCuaTungNuocTrongJson() {
        JsonNode countryToLang = json().get("countryToLang");
        countryToLang.fieldNames().forEachRemaining(country ->
                assertEquals(countryToLang.get(country).asText(), LanguageResolver.fromCountry(country),
                        "fromCountry(" + country + ") lech khoi " + RESOURCE));
    }

    /**
     * Bang trong bo nho phai la anh xa 1-1 cua JSON — khong thua ban ghi nao duoc them
     * bang code, khong thieu ban ghi nao bi bo qua luc nap.
     */
    @Test
    void bangTrongBoNhoKhopChinhXacVoiJson() {
        Map<String, String> loaded = LanguageResolver.countryToLang();
        JsonNode countryToLang = json().get("countryToLang");

        assertEquals(countryToLang.size(), loaded.size(),
                "So ban ghi lech: JSON=" + countryToLang.size() + " loaded=" + loaded.size());
        countryToLang.fieldNames().forEachRemaining(country ->
                assertEquals(countryToLang.get(country).asText(), loaded.get(country), "Lech tai " + country));
    }

    @Test
    void nuocKhongNamTrongBangRotVeDefaultLang() {
        // US/JP/DE khong nam trong bang → "en", KHONG phai "vi".
        // (FR/ES tung o day; tu dot mo fr/es chung da co ban ghi rieng — xem test duoi.)
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("US"));
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("JP"));
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("DE"));
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry(null));
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("   "));
        assertEquals("en", LanguageResolver.DEFAULT_LANG,
                "Default doi sang khac 'en' la quyet dinh san pham (brand quoc te) — sua test co y neu that su doi.");
    }

    @Test
    void maNuocKhongPhanBietHoaThuongVaKhoangTrang() {
        assertEquals("vi", LanguageResolver.fromCountry("vn"));
        assertEquals("vi", LanguageResolver.fromCountry(" VN "));
    }

    /**
     * Moi lang duoc gan cho mot nuoc PHAI nam trong supportedLangs, neu khong partner
     * nuoc do duoc gan sourceLang ma he thong khong co dictionary lan pipeline dich.
     */
    @Test
    void moiLangTrongBangDeuNamTrongSupportedLangs() {
        List<String> supported = LanguageResolver.supportedLangs();
        List<String> lac = new ArrayList<>();
        LanguageResolver.countryToLang().forEach((country, lang) -> {
            if (!supported.contains(lang)) lac.add(country + "→" + lang);
        });
        assertTrue(lac.isEmpty(), "Lang ngoai supportedLangs " + supported + ": " + lac);
    }

    @Test
    void moiKhoaTrongBangDeuLaMaIsoHopLe() {
        List<String> saiMa = LanguageResolver.countryToLang().keySet().stream()
                .filter(c -> !List.of(Locale.getISOCountries()).contains(c))
                .toList();
        assertTrue(saiMa.isEmpty(), "Khoa khong phai ISO 3166-1 alpha-2: " + saiMa);
    }

    @Test
    void defaultLangNamTrongSupportedLangs() {
        assertTrue(LanguageResolver.supportedLangs().contains(LanguageResolver.DEFAULT_LANG),
                "defaultLang=" + LanguageResolver.DEFAULT_LANG + " ngoai " + LanguageResolver.supportedLangs());
    }

    @Test
    void supportedLangsKhongTrungLap() {
        List<String> langs = LanguageResolver.supportedLangs();
        assertEquals(langs.size(), langs.stream().distinct().count(), "supportedLangs co ban ghi trung: " + langs);
    }

    /**
     * Khong duoc dich noi dung sang ngon ngu ma giao dien khong co dictionary — ban
     * dich se nam trong DB nhung khong co man hinh nao hien duoc.
     */
    @Test
    void contentTranslationLangsLaTapConCuaSupportedLangs() {
        List<String> thua = LanguageResolver.contentTranslationLangs().stream()
                .filter(l -> !LanguageResolver.supportedLangs().contains(l))
                .toList();
        assertTrue(thua.isEmpty(), "contentTranslationLangs co lang ngoai supportedLangs: " + thua);
    }

    /**
     * Neo quyet dinh cua dot nay: fr/es MO GIAO DIEN nhung CHUA bat dich noi dung
     * tenant (tranh chi phi Azure khi chua co tenant Phap ngu / Tay Ban Nha ngu nao).
     * Khi nao bat that su thi sua test nay cung luc — co chu dich, khong lo lot.
     */
    @Test
    void frVaEsMoGiaoDienNhungChuaBatDichNoiDungTenant() {
        assertTrue(LanguageResolver.supportedLangs().containsAll(List.of("fr", "es")));
        assertFalse(LanguageResolver.contentTranslationLangs().contains("fr"));
        assertFalse(LanguageResolver.contentTranslationLangs().contains("es"));
    }

    @Test
    void supportedLangsKhopVoiJson() {
        List<String> tuJson = new ArrayList<>();
        json().get("supportedLangs").forEach(n -> tuJson.add(n.asText()));
        assertEquals(tuJson, LanguageResolver.supportedLangs());
    }

    @Test
    void isSupportedLangChapNhanHoaThuongVaTuChoiLangLa() {
        assertTrue(LanguageResolver.isSupportedLang("VI"));
        assertTrue(LanguageResolver.isSupportedLang("en"));
        assertTrue(LanguageResolver.isSupportedLang("fr"));
        assertTrue(LanguageResolver.isSupportedLang("es"));
        assertFalse(LanguageResolver.isSupportedLang("de"), "de chua duoc them — doi khi nao them that su");
        assertFalse(LanguageResolver.isSupportedLang(null));
    }

    /**
     * Neo dot mo thi truong Phap ngu / Tay Ban Nha ngu (xem country-locale.json).
     * Ten test la thu nguoi sau doc duoc khi no do.
     */
    @Test
    void thiTruongPhapNguVaTayBanNhaNguDuocMapDungNgonNgu() {
        for (String phapNgu : List.of("FR", "BE", "MC", "CI", "SN", "CM", "ML", "BF",
                "NE", "TD", "TG", "BJ", "GA", "CG", "GN", "MG", "MA")) {
            assertEquals("fr", LanguageResolver.fromCountry(phapNgu), phapNgu + " phai ra tieng Phap");
        }
        for (String tbnNgu : List.of("ES", "MX", "CO", "AR", "CL", "PE", "UY", "BO", "PY",
                "EC", "GT", "HN", "SV", "NI", "CR", "PA", "DO", "PR")) {
            assertEquals("es", LanguageResolver.fromCountry(tbnNgu), tbnNgu + " phai ra tieng Tay Ban Nha");
        }
    }

    /**
     * Cuba va Venezuela bi BO RA KHOI dot nay MOT CACH CO Y (cam van / sieu lam phat
     * lam ty gia khong dung duoc). Test nay giu quyet dinh do hien ra thay vi de no
     * chim trong lich su commit — ai muon mo lai thi sua test truoc, co chu dich.
     */
    @Test
    void cubaVaVenezuelaChuaMoTrongDotNay() {
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("CU"));
        assertEquals(LanguageResolver.DEFAULT_LANG, LanguageResolver.fromCountry("VE"));
    }

    /**
     * {@code isSupported} (ma nuoc hop le) KHAC {@code fromCountry} (co ban dich chua):
     * Moovpark da mo global nen moi ma ISO deu ghi duoc vao truong country, chi rieng
     * ngon ngu la gioi han. Neu ai do siet {@code isSupported} ve dung 8 nuoc trong bang
     * thi endpoint ghi country se tu choi partner Phap/My — test nay do do.
     */
    @Test
    void moiMaIsoHopLeDeuGhiDuocVaoTruongCountry() {
        assertTrue(LanguageResolver.isSupported("FR"));
        assertTrue(LanguageResolver.isSupported("US"));
        assertTrue(LanguageResolver.isSupported("vn"));
        assertFalse(LanguageResolver.isSupported("UK"), "UK khong phai ISO 3166-1 (dung la GB)");
        assertFalse(LanguageResolver.isSupported(null));
    }
}
