package com.moovpark.moovparkbackend.utils;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Fixed UI labels used by generated student-report PDFs. Tenant-authored text remains unchanged. */
public final class StudentReportI18n {

    private StudentReportI18n() {}

    public enum Key { REPORT, NAME, LEVEL, CLASS_NAME, TRAINER_NOTES, NO_SECTIONS, RESULTS }

    private static final Map<String, Map<Key, String>> TABLES = new java.util.HashMap<>();

    static {
        register("en", "REPORT", "NAME", "LEVEL", "CLASS", "TRAINER NOTES", "No sections defined yet.", "RESULTS");
        register("vi", "BÁO CÁO", "HỌ TÊN", "CẤP ĐỘ", "LỚP", "NHẬN XÉT CỦA GIÁO VIÊN", "Chưa có nội dung đánh giá.", "KẾT QUẢ");
        register("zh", "报告", "姓名", "级别", "班级", "教师评语", "尚未设置评估内容。", "结果");
        register("th", "รายงาน", "ชื่อ", "ระดับ", "ชั้นเรียน", "ความคิดเห็นของครู", "ยังไม่ได้กำหนดหัวข้อการประเมิน", "ผลลัพธ์");
        register("id", "LAPORAN", "NAMA", "TINGKAT", "KELAS", "CATATAN GURU", "Belum ada bagian penilaian.", "HASIL");
        register("ms", "LAPORAN", "NAMA", "TAHAP", "KELAS", "CATATAN GURU", "Belum ada bahagian penilaian.", "KEPUTUSAN");
        register("fr", "RAPPORT", "NOM", "NIVEAU", "CLASSE", "OBSERVATIONS DE L’ENSEIGNANT", "Aucune section d’évaluation n’est encore définie.", "RÉSULTATS");
        register("es", "INFORME", "NOMBRE", "NIVEL", "CLASE", "OBSERVACIONES DEL DOCENTE", "Aún no se han definido secciones de evaluación.", "RESULTADOS");
    }

    private static void register(String lang, String... values) {
        Map<Key, String> table = new EnumMap<>(Key.class);
        Key[] keys = Key.values();
        for (int i = 0; i < keys.length; i++) table.put(keys[i], values[i]);
        TABLES.put(lang, table);
    }

    public static String t(String lang, Key key) {
        String normalized = lang == null ? "en" : lang.trim().toLowerCase(Locale.ROOT);
        int separator = normalized.indexOf('-');
        if (separator > 0) normalized = normalized.substring(0, separator);
        return TABLES.getOrDefault(normalized, TABLES.get("en")).get(key);
    }
}
