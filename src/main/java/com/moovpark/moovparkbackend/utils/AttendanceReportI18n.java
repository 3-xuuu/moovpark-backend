package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dịch tập trung cho báo cáo điểm danh PDF ({@code AttendanceReportServiceImpl.exportPdf}).
 *
 * <p>Cùng phong cách {@link SchoolReportI18n} / {@link PayrollI18n}: bảng hằng Java, key
 * type-safe qua enum, greppable, KHÔNG dùng MessageSource (PDF render ngoài request scope).</p>
 */
public final class AttendanceReportI18n {

    private AttendanceReportI18n() {}

    /** Fallback cho mã ngôn ngữ không được sản phẩm hỗ trợ. */
    private static final String FALLBACK = "en";

    public enum Key {
        TITLE,
        SEC_OVERVIEW, KPI_ATTENDANCE_RATE, KPI_SESSIONS_RECORDED, KPI_TEACHER_CHECKIN, KPI_SLOTS_NOT_RECORDED,
        COL_METRIC, COL_SLOT_COUNT,
        ROW_PRESENT, ROW_LATE, ROW_ABSENT, ROW_LEAVE_APPROVED, ROW_LEAVE_REQUESTED, ROW_NOT_RECORDED, ROW_TOTAL_SLOTS,
        SEC_ATTENTION, ATTENTION_EMPTY,
        COL_STUDENT, COL_CLASS, COL_ABSENT_STREAK, COL_RATE,
        SEC_BY_CLASS, BY_CLASS_EMPTY,
        COL_BRANCH, COL_SESSIONS, COL_NOT_RECORDED
    }

    private static final Map<Key, String> VI = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);
    private static final Map<Key, String> ZH = new EnumMap<>(Key.class);
    private static final Map<Key, String> TH = new EnumMap<>(Key.class);
    private static final Map<Key, String> ID = new EnumMap<>(Key.class);
    private static final Map<Key, String> MS = new EnumMap<>(Key.class);
    private static final Map<Key, String> FR = new EnumMap<>(Key.class);
    private static final Map<Key, String> ES = new EnumMap<>(Key.class);

    private static final Map<String, Map<Key, String>> BY_LANG = Map.of(
            "vi", VI, "en", EN, "zh", ZH, "th", TH, "id", ID, "ms", MS, "fr", FR, "es", ES);

    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        reg(Key.TITLE, "Báo cáo điểm danh", "Attendance report", "考勤报告", "รายงานการเข้าเรียน", "Laporan kehadiran", "Laporan kehadiran");

        reg(Key.SEC_OVERVIEW, "Tổng quan", "Overview", "概览", "ภาพรวม", "Ikhtisar", "Gambaran keseluruhan");
        reg(Key.KPI_ATTENDANCE_RATE, "Tỉ lệ chuyên cần", "Attendance rate", "出勤率", "อัตราการเข้าเรียน", "Tingkat kehadiran", "Kadar kehadiran");
        reg(Key.KPI_SESSIONS_RECORDED, "Buổi đã điểm danh", "Sessions recorded", "已记录课时", "คาบที่บันทึกแล้ว", "Sesi tercatat", "Sesi direkodkan");
        reg(Key.KPI_TEACHER_CHECKIN, "GV đã check-in", "Teacher checked in", "教师已签到", "ครูเช็คอินแล้ว", "Guru check-in", "Guru daftar masuk");
        reg(Key.KPI_SLOTS_NOT_RECORDED, "Lượt chưa điểm danh", "Slots not recorded", "未记录人次", "จำนวนที่ยังไม่บันทึก", "Slot belum tercatat", "Slot belum direkodkan");

        reg(Key.COL_METRIC, "Chỉ số", "Metric", "指标", "ตัวชี้วัด", "Metrik", "Metrik");
        reg(Key.COL_SLOT_COUNT, "Số lượt", "Count", "人次", "จำนวน", "Jumlah", "Bilangan");

        reg(Key.ROW_PRESENT, "Có mặt", "Present", "出勤", "มาเรียน", "Hadir", "Hadir");
        reg(Key.ROW_LATE, "Đi muộn", "Late", "迟到", "มาสาย", "Terlambat", "Lewat");
        reg(Key.ROW_ABSENT, "Vắng không phép", "Absent (unexcused)", "无故缺勤", "ขาดเรียนไม่มีเหตุผล", "Tidak hadir tanpa izin", "Tidak hadir tanpa kebenaran");
        reg(Key.ROW_LEAVE_APPROVED, "Nghỉ có phép", "Excused leave", "请假", "ลาโดยได้รับอนุมัติ", "Izin disetujui", "Cuti diluluskan");
        reg(Key.ROW_LEAVE_REQUESTED, "Đang xin nghỉ", "Leave pending", "请假待批", "กำลังขอลา", "Izin diajukan", "Cuti dalam permohonan");
        reg(Key.ROW_NOT_RECORDED, "Chưa điểm danh", "Not recorded", "未记录", "ยังไม่บันทึก", "Belum tercatat", "Belum direkodkan");
        reg(Key.ROW_TOTAL_SLOTS, "Tổng lượt", "Total slots", "总人次", "จำนวนรวม", "Total slot", "Jumlah slot");

        reg(Key.SEC_ATTENTION, "Học sinh cần chú ý (vắng liên tiếp ≥ {0} buổi)",
                "Students needing attention (≥ {0} consecutive absences)",
                "需关注学生（连续缺勤 ≥ {0} 次）",
                "นักเรียนที่ต้องเฝ้าระวัง (ขาดต่อเนื่อง ≥ {0} ครั้ง)",
                "Siswa yang perlu perhatian (absen berturut-turut ≥ {0})",
                "Pelajar perlu perhatian (tidak hadir berturut-turut ≥ {0})");
        reg(Key.ATTENTION_EMPTY, "Không có học sinh nào trong ngưỡng cảnh báo.",
                "No students in the alert threshold.", "没有学生达到预警阈值。",
                "ไม่มีนักเรียนที่เข้าเกณฑ์แจ้งเตือน", "Tidak ada siswa dalam ambang peringatan.",
                "Tiada pelajar dalam ambang amaran.");
        reg(Key.COL_STUDENT, "Học sinh", "Student", "学生", "นักเรียน", "Siswa", "Pelajar");
        reg(Key.COL_CLASS, "Lớp", "Class", "班级", "ชั้นเรียน", "Kelas", "Kelas");
        reg(Key.COL_ABSENT_STREAK, "Vắng liên tiếp", "Consecutive absences", "连续缺勤", "ขาดต่อเนื่อง", "Absen berturut-turut", "Tidak hadir berturut-turut");
        reg(Key.COL_RATE, "Tỉ lệ", "Rate", "比率", "อัตรา", "Tingkat", "Kadar");

        reg(Key.SEC_BY_CLASS, "Theo lớp", "By class", "按班级", "แยกตามชั้นเรียน", "Menurut kelas", "Mengikut kelas");
        reg(Key.BY_CLASS_EMPTY, "Không có buổi học nào trong khoảng này.",
                "No sessions in this range.", "此期间内没有课时。",
                "ไม่มีคาบเรียนในช่วงนี้", "Tidak ada sesi dalam rentang ini.", "Tiada sesi dalam julat ini.");
        reg(Key.COL_BRANCH, "Chi nhánh", "Branch", "分支", "สาขา", "Cabang", "Cawangan");
        reg(Key.COL_SESSIONS, "Buổi", "Sessions", "课时", "คาบเรียน", "Sesi", "Sesi");
        reg(Key.COL_NOT_RECORDED, "Chưa điểm danh", "Not recorded", "未记录", "ยังไม่บันทึก", "Belum tercatat", "Belum direkodkan");

        regFrEs(Key.TITLE, "Rapport de présence", "Informe de asistencia");
        regFrEs(Key.SEC_OVERVIEW, "Vue d’ensemble", "Resumen");
        regFrEs(Key.KPI_ATTENDANCE_RATE, "Taux de présence", "Tasa de asistencia");
        regFrEs(Key.KPI_SESSIONS_RECORDED, "Séances enregistrées", "Sesiones registradas");
        regFrEs(Key.KPI_TEACHER_CHECKIN, "Enseignant enregistré", "Docente registrado");
        regFrEs(Key.KPI_SLOTS_NOT_RECORDED, "Présences non enregistrées", "Asistencias no registradas");
        regFrEs(Key.COL_METRIC, "Indicateur", "Indicador");
        regFrEs(Key.COL_SLOT_COUNT, "Nombre", "Cantidad");
        regFrEs(Key.ROW_PRESENT, "Présent", "Presente");
        regFrEs(Key.ROW_LATE, "En retard", "Tarde");
        regFrEs(Key.ROW_ABSENT, "Absent sans justification", "Ausente sin justificar");
        regFrEs(Key.ROW_LEAVE_APPROVED, "Absence justifiée", "Ausencia justificada");
        regFrEs(Key.ROW_LEAVE_REQUESTED, "Demande d’absence en attente", "Solicitud de ausencia pendiente");
        regFrEs(Key.ROW_NOT_RECORDED, "Non enregistré", "No registrado");
        regFrEs(Key.ROW_TOTAL_SLOTS, "Total des présences", "Total de asistencias");
        regFrEs(Key.SEC_ATTENTION, "Élèves à surveiller (≥ {0} absences consécutives)",
                "Estudiantes que requieren atención (≥ {0} ausencias consecutivas)");
        regFrEs(Key.ATTENTION_EMPTY, "Aucun élève n’atteint le seuil d’alerte.",
                "Ningún estudiante alcanza el umbral de alerta.");
        regFrEs(Key.COL_STUDENT, "Élève", "Estudiante");
        regFrEs(Key.COL_CLASS, "Classe", "Clase");
        regFrEs(Key.COL_ABSENT_STREAK, "Absences consécutives", "Ausencias consecutivas");
        regFrEs(Key.COL_RATE, "Taux", "Tasa");
        regFrEs(Key.SEC_BY_CLASS, "Par classe", "Por clase");
        regFrEs(Key.BY_CLASS_EMPTY, "Aucune séance sur cette période.", "No hay sesiones en este período.");
        regFrEs(Key.COL_BRANCH, "Site", "Sede");
        regFrEs(Key.COL_SESSIONS, "Séances", "Sesiones");
        regFrEs(Key.COL_NOT_RECORDED, "Non enregistré", "No registrado");
        verifyComplete();
    }

    private static void regFrEs(Key key, String fr, String es) {
        FR.put(key, fr);
        ES.put(key, es);
    }

    private static void verifyComplete() {
        BY_LANG.forEach((lang, table) -> {
            if (table.size() != Key.values().length) {
                throw new IllegalStateException("Attendance report translations incomplete for " + lang);
            }
        });
    }

    /** Lấy text dịch theo lang. Fallback: bảng(lang) → bảng(FALLBACK). */
    public static String t(String lang, Key key, Object... args) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String tpl = table.get(key);
        if (tpl == null) tpl = BY_LANG.get(FALLBACK).get(key);
        return (args == null || args.length == 0) ? tpl : MessageFormat.format(tpl, args);
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        int separator = l.indexOf('-');
        if (separator > 0) l = l.substring(0, separator);
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
