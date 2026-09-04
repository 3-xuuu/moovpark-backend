package com.moovpark.moovparkbackend.utils;

import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dịch tập trung cho bố cục chứng chỉ Academy mặc định
 * ({@code AcademyCertificateServiceImpl.defaultHtml}) — chỉ dùng khi khoá KHÔNG gắn
 * {@code certificateTemplateId} riêng (mẫu tenant tự soạn text nên không cần i18n).
 *
 * <p>Cùng phong cách {@link SchoolReportI18n} / {@link PayrollI18n} / {@link AttendanceReportI18n}:
 * bảng hằng Java, key type-safe qua enum, greppable, KHÔNG dùng MessageSource (PDF render
 * ngoài request scope).</p>
 */
public final class AcademyCertificateI18n {

    private AcademyCertificateI18n() {}

    /**
     * Fallback khi lang khong co bang dich trong catalog nay.
     *
     * <p>WHY "en" chu khong phai "vi"? Catalog nay chi phu 6 ngon ngu dau. Mo them
     * ngon ngu giao dien (fr/es) ma chua kip soan bang dich thi user Phap/Tay Ban Nha
     * nhan tieng Viet — te hon nhieu so voi tieng Anh. Voi 6 ngon ngu cu khong doi gi
     * vi chung deu co bang rieng, khong bao gio roi vao fallback.</p>
     */
    private static final String FALLBACK = "en";

    public enum Key {
        HEADING, SUB, COURSE_PREFIX, DATE_PREFIX, SCORE_PREFIX, CERT_NO_PREFIX
    }

    private static final Map<Key, String> VI = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);
    private static final Map<Key, String> ZH = new EnumMap<>(Key.class);
    private static final Map<Key, String> TH = new EnumMap<>(Key.class);
    private static final Map<Key, String> ID = new EnumMap<>(Key.class);
    private static final Map<Key, String> MS = new EnumMap<>(Key.class);

    private static final Map<String, Map<Key, String>> BY_LANG = Map.of(
            "vi", VI, "en", EN, "zh", ZH, "th", TH, "id", ID, "ms", MS);

    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        reg(Key.HEADING, "CHỨNG CHỈ HOÀN THÀNH", "CERTIFICATE OF COMPLETION", "结业证书", "ประกาศนียบัตรสำเร็จหลักสูตร", "SERTIFIKAT PENYELESAIAN", "SIJIL PENYELESAIAN");
        reg(Key.SUB, "Chứng nhận rằng", "This certifies that", "兹证明", "รับรองว่า", "Dengan ini menyatakan bahwa", "Dengan ini disahkan bahawa");
        reg(Key.COURSE_PREFIX, "đã hoàn thành khoá học", "has completed the course", "已完成课程", "ได้สำเร็จหลักสูตร", "telah menyelesaikan kursus", "telah menamatkan kursus");
        reg(Key.DATE_PREFIX, "Ngày cấp:", "Issued on:", "颁发日期：", "วันที่ออก:", "Tanggal terbit:", "Tarikh dikeluarkan:");
        reg(Key.SCORE_PREFIX, " · Điểm bài thi cuối khoá: ", " · Final exam score: ", " · 结业考试成绩：", " · คะแนนสอบปลายหลักสูตร: ", " · Nilai ujian akhir: ", " · Markah peperiksaan akhir: ");
        reg(Key.CERT_NO_PREFIX, "Mã chứng chỉ:", "Certificate No.:", "证书编号：", "เลขที่ประกาศนียบัตร:", "No. Sertifikat:", "No. Sijil:");
    }

    /** Lấy text dịch theo lang. Fallback: bảng(lang) → bảng(FALLBACK). */
    public static String t(String lang, Key key) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String v = table.get(key);
        return v != null ? v : BY_LANG.get(FALLBACK).get(key);
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase();
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
