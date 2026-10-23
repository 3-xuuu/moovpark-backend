package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dich cho export Excel danh sach ung vien (admin kanban /recruitment).
 * Mirror StudentImportI18n — xem WHY tu cuon catalog o do, khong lap lai.
 */
public final class JobApplicationExportI18n {

    private JobApplicationExportI18n() {}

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
        SHEET_NAME,
        H_NAME, H_HEADLINE, H_EMAIL, H_PHONE, H_YEARS_EXP, H_STAGE, H_APPLIED_AT,
        H_VIEWED, H_RATING, H_NOTE, H_CV_URL, H_VIDEO_URL, H_INTERVIEW_AT,
        H_JOB, H_MATCH,
        STAGE_NEW, STAGE_SCREENING, STAGE_INTERVIEW, STAGE_OFFER, STAGE_HIRED, STAGE_REJECTED,
        YES, NO,
        EXPORTED_BY // {0}=ten nguoi xuat, {1}=thoi diem xuat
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
        reg(Key.SHEET_NAME, "Ứng viên", "Applicants", "申请人", "ผู้สมัคร", "Pelamar", "Pemohon");

        reg(Key.H_NAME, "Họ tên", "Name", "姓名", "ชื่อ", "Nama", "Nama");
        reg(Key.H_HEADLINE, "Chức danh", "Headline", "职位", "ตำแหน่ง", "Headline", "Headline");
        reg(Key.H_EMAIL, "Email", "Email", "邮箱", "อีเมล", "Email", "E-mel");
        reg(Key.H_PHONE, "SĐT", "Phone", "电话", "โทรศัพท์", "Telepon", "Telefon");
        reg(Key.H_YEARS_EXP, "Số năm KN", "Years of experience", "工作年限", "ปีประสบการณ์", "Tahun pengalaman", "Tahun pengalaman");
        reg(Key.H_STAGE, "Trạng thái", "Stage", "阶段", "สถานะ", "Tahap", "Peringkat");
        reg(Key.H_APPLIED_AT, "Ngày nộp", "Applied on", "申请日期", "วันที่สมัคร", "Tanggal melamar", "Tarikh memohon");
        reg(Key.H_VIEWED, "Đã xem", "Viewed", "已查看", "ดูแล้ว", "Sudah dilihat", "Sudah dilihat");
        reg(Key.H_RATING, "Đánh giá", "Rating", "评分", "คะแนน", "Peringkat", "Penilaian");
        reg(Key.H_NOTE, "Ghi chú", "Note", "备注", "หมายเหตุ", "Catatan", "Nota");
        reg(Key.H_CV_URL, "Link CV", "CV link", "简历链接", "ลิงก์ CV", "Tautan CV", "Pautan CV");
        reg(Key.H_VIDEO_URL, "Link video", "Video link", "视频链接", "ลิงก์วิดีโอ", "Tautan video", "Pautan video");
        reg(Key.H_JOB, "Tin tuyển dụng", "Job post", "职位发布", "ประกาศงาน", "Lowongan", "Iklan jawatan");
        reg(Key.H_MATCH, "Mức khớp (%)", "Match (%)", "匹配度 (%)", "ความเหมาะสม (%)", "Kecocokan (%)", "Padanan (%)");
        reg(Key.H_INTERVIEW_AT, "Lịch phỏng vấn", "Interview time", "面试时间", "เวลาสัมภาษณ์", "Waktu wawancara", "Masa temu duga");

        reg(Key.STAGE_NEW, "Mới", "New", "新申请", "ใหม่", "Baru", "Baharu");
        reg(Key.STAGE_SCREENING, "Sàng lọc", "Screening", "初筛", "คัดกรอง", "Penyaringan", "Saringan");
        reg(Key.STAGE_INTERVIEW, "Phỏng vấn", "Interview", "面试", "สัมภาษณ์", "Wawancara", "Temu duga");
        reg(Key.STAGE_OFFER, "Đề nghị", "Offer", "录用意向", "ข้อเสนอ", "Penawaran", "Tawaran");
        reg(Key.STAGE_HIRED, "Đã tuyển", "Hired", "已录用", "รับเข้าทำงานแล้ว", "Diterima", "Diambil bekerja");
        reg(Key.STAGE_REJECTED, "Từ chối", "Rejected", "已拒绝", "ปฏิเสธ", "Ditolak", "Ditolak");

        reg(Key.YES, "Có", "Yes", "是", "ใช่", "Ya", "Ya");
        reg(Key.NO, "Chưa", "No", "否", "ยังไม่", "Belum", "Belum");

        reg(Key.EXPORTED_BY,
                "Xuất bởi {0} lúc {1}", "Exported by {0} at {1}", "由 {0} 于 {1} 导出",
                "ส่งออกโดย {0} เมื่อ {1}", "Diekspor oleh {0} pada {1}", "Dieksport oleh {0} pada {1}");
    }

    public static String t(String lang, Key key, Object... args) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String tpl = table.get(key);
        if (tpl == null) tpl = BY_LANG.get(FALLBACK).get(key);
        return (args == null || args.length == 0) ? tpl : MessageFormat.format(tpl, args);
    }

    /** Nhãn stage — tra nguyên chuỗi hiển thị theo enum ApplicationStage. */
    public static String stageLabel(String lang, com.moovpark.moovparkbackend.models.enums.ApplicationStage stage) {
        Key key = switch (stage) {
            case NEW -> Key.STAGE_NEW;
            case SCREENING -> Key.STAGE_SCREENING;
            case INTERVIEW -> Key.STAGE_INTERVIEW;
            case OFFER -> Key.STAGE_OFFER;
            case HIRED -> Key.STAGE_HIRED;
            case REJECTED -> Key.STAGE_REJECTED;
        };
        return t(lang, key);
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase();
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
