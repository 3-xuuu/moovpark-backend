package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dịch tập trung cho báo cáo tháng PDF ({@code SchoolReportPdfService}).
 *
 * <p>Cùng phong cách {@link StudentImportI18n}: bảng hằng Java, key type-safe qua enum,
 * greppable, KHÔNG dùng MessageSource. Service lo trình bày HTML; bản dịch là dữ liệu
 * thuần tách riêng để thêm/sửa ngôn ngữ không đụng logic layout.</p>
 *
 * <p>Template CÓ tham số dùng {@code {0}} (MessageFormat) → PHẢI tránh dấu nháy đơn.
 * Template không tham số trả nguyên văn.</p>
 */
public final class SchoolReportI18n {

    private SchoolReportI18n() {}

    /** Fallback cho mã ngôn ngữ không được sản phẩm hỗ trợ. */
    private static final String FALLBACK = "en";

    public enum Key {
        BANNER, PERIOD,
        LBL_CONVERT_RATE, LBL_REVENUE, LBL_RESPONSE, LBL_ACTIVITY,
        HINT_CONVERT, HINT_REVENUE, HINT_RESPONSE, HINT_ACTIVITY,
        SEC_ATTENTION, SLA_NOTE, ALERT_LEAD_LATE, ALERT_MSG_LATE, ALERT_AWAITING,
        SEC_TARGETS, COL_ACTUAL, COL_TARGET, COL_PROGRESS, BAR_NOT_SET,
        SEC_SALES, SALES_EMPTY, COL_STAFF, COL_WON, COL_CONVERT, COL_RESPONSE, COL_SLA_LATE,
        SEC_TREND, COL_MONTH, COL_LEAD,
        METRIC_WON, FOOTER, MIN_SUFFIX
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
        reg(Key.BANNER, "BÁO CÁO THÁNG", "MONTHLY REPORT", "月度报告", "รายงานประจำเดือน", "LAPORAN BULANAN", "LAPORAN BULANAN");
        reg(Key.PERIOD, "Kỳ", "Period", "周期", "งวด", "Periode", "Tempoh");

        reg(Key.LBL_CONVERT_RATE, "Tỉ lệ chuyển đổi", "Conversion rate", "转化率", "อัตราการเปลี่ยน", "Tingkat konversi", "Kadar penukaran");
        reg(Key.LBL_REVENUE, "Doanh thu", "Revenue", "营收", "รายได้", "Pendapatan", "Hasil");
        reg(Key.LBL_RESPONSE, "Phản hồi trung bình", "Avg response", "平均响应", "การตอบกลับเฉลี่ย", "Respons rata-rata", "Respons purata");
        reg(Key.LBL_ACTIVITY, "Việc chăm sóc", "Care activities", "跟进记录", "กิจกรรมดูแล", "Aktivitas perawatan", "Aktiviti jagaan");

        reg(Key.HINT_CONVERT, "{0}/{1} lead chốt", "{0}/{1} leads won", "{0}/{1} 条线索成交", "{0}/{1} ลีดที่ปิดได้", "{0}/{1} prospek berhasil", "{0}/{1} prospek berjaya");
        reg(Key.HINT_REVENUE, "từ lead chốt trong kỳ", "from won leads this period", "来自本期成交线索", "จากลีดที่ปิดในงวดนี้", "dari prospek berhasil periode ini", "daripada prospek berjaya tempoh ini");
        reg(Key.HINT_RESPONSE, "từ lúc lead vào đến lần chạm đầu", "from lead arrival to first contact", "从线索进入到首次联系", "จากลีดเข้ามาถึงการติดต่อครั้งแรก", "dari prospek masuk hingga kontak pertama", "dari prospek masuk hingga hubungan pertama");
        reg(Key.HINT_ACTIVITY, "gọi / nhắn / gặp đã ghi", "calls / messages / meetings logged", "已记录的通话/消息/会面", "บันทึกโทร/ข้อความ/พบปะ", "panggilan / pesan / pertemuan tercatat", "panggilan / mesej / pertemuan direkod");

        reg(Key.SEC_ATTENTION, "Cần chú ý", "Needs attention", "需要关注", "ต้องให้ความสนใจ", "Perlu perhatian", "Perlu perhatian");
        reg(Key.SLA_NOTE, "Ngưỡng phản hồi của trường: {0}", "School response threshold: {0}", "机构响应阈值：{0}", "เกณฑ์การตอบกลับของโรงเรียน: {0}", "Ambang respons sekolah: {0}", "Ambang respons sekolah: {0}");
        reg(Key.ALERT_LEAD_LATE, "Lead phản hồi trễ", "Leads contacted late", "线索响应超时", "ลีดตอบกลับช้า", "Prospek terlambat direspons", "Prospek lewat dihubungi");
        reg(Key.ALERT_MSG_LATE, "Tin nhắn trả lời trễ", "Messages replied late", "消息回复超时", "ข้อความตอบช้า", "Pesan terlambat dibalas", "Mesej lewat dibalas");
        reg(Key.ALERT_AWAITING, "Phụ huynh đang chờ", "Parents awaiting reply", "家长等待回复", "ผู้ปกครองรอตอบกลับ", "Orang tua menunggu balasan", "Ibu bapa menunggu balasan");

        reg(Key.SEC_TARGETS, "Chỉ tiêu", "Targets", "目标", "เป้าหมาย", "Target", "Sasaran");
        reg(Key.COL_ACTUAL, "Thực đạt", "Actual", "实际", "จริง", "Aktual", "Sebenar");
        reg(Key.COL_TARGET, "Mục tiêu", "Target", "目标", "เป้าหมาย", "Target", "Sasaran");
        reg(Key.COL_PROGRESS, "Tiến độ", "Progress", "进度", "ความคืบหน้า", "Progres", "Kemajuan");
        reg(Key.BAR_NOT_SET, "chưa đặt", "not set", "未设置", "ยังไม่ตั้ง", "belum diatur", "belum ditetapkan");

        reg(Key.SEC_SALES, "Xếp hạng tư vấn viên", "Sales ranking", "顾问排名", "อันดับที่ปรึกษาการขาย", "Peringkat sales", "Ranking jualan");
        reg(Key.SALES_EMPTY, "Chưa có nhân viên tư vấn nào trong kỳ này.", "No sales staff in this period.", "本期暂无顾问。", "ไม่มีพนักงานขายในงวดนี้", "Belum ada staf sales pada periode ini.", "Tiada kakitangan jualan dalam tempoh ini.");
        reg(Key.COL_STAFF, "Nhân viên", "Staff", "员工", "พนักงาน", "Staf", "Kakitangan");
        reg(Key.COL_WON, "Chốt", "Won", "成交", "ปิดได้", "Berhasil", "Berjaya");
        reg(Key.COL_CONVERT, "Chuyển đổi", "Convert", "转化", "เปลี่ยน", "Konversi", "Penukaran");
        reg(Key.COL_RESPONSE, "Phản hồi", "Response", "响应", "ตอบกลับ", "Respons", "Respons");
        reg(Key.COL_SLA_LATE, "Trễ SLA", "SLA late", "SLA 超时", "เกิน SLA", "Telat SLA", "Lewat SLA");

        reg(Key.SEC_TREND, "Doanh thu {0} tháng gần nhất", "Revenue, last {0} months", "近 {0} 个月营收", "รายได้ {0} เดือนล่าสุด", "Pendapatan {0} bulan terakhir", "Hasil {0} bulan terakhir");
        reg(Key.COL_MONTH, "Tháng", "Month", "月份", "เดือน", "Bulan", "Bulan");
        reg(Key.COL_LEAD, "Lead", "Leads", "线索", "ลีด", "Prospek", "Prospek");

        reg(Key.METRIC_WON, "Số lead chốt", "Leads won", "成交线索数", "จำนวนลีดที่ปิด", "Jumlah prospek berhasil", "Bilangan prospek berjaya");
        reg(Key.FOOTER, "Sinh tự động bởi MoovPark · {0}", "Generated automatically by MoovPark · {0}", "由 MoovPark 自动生成 · {0}", "สร้างอัตโนมัติโดย MoovPark · {0}", "Dibuat otomatis oleh MoovPark · {0}", "Dijana automatik oleh MoovPark · {0}");
        reg(Key.MIN_SUFFIX, "phút", "min", "分钟", "นาที", "mnt", "min");

        regFrEs(Key.BANNER, "RAPPORT MENSUEL", "INFORME MENSUAL");
        regFrEs(Key.PERIOD, "Période", "Período");
        regFrEs(Key.LBL_CONVERT_RATE, "Taux de conversion", "Tasa de conversión");
        regFrEs(Key.LBL_REVENUE, "Chiffre d’affaires", "Ingresos");
        regFrEs(Key.LBL_RESPONSE, "Délai de réponse moyen", "Respuesta media");
        regFrEs(Key.LBL_ACTIVITY, "Activités de suivi", "Actividades de seguimiento");
        regFrEs(Key.HINT_CONVERT, "{0}/{1} prospects conclus", "{0}/{1} prospectos cerrados");
        regFrEs(Key.HINT_REVENUE, "issus des prospects conclus sur la période", "de prospectos cerrados en el período");
        regFrEs(Key.HINT_RESPONSE, "de l’arrivée du prospect au premier contact", "desde la llegada del prospecto hasta el primer contacto");
        regFrEs(Key.HINT_ACTIVITY, "appels / messages / rendez-vous enregistrés", "llamadas / mensajes / reuniones registradas");
        regFrEs(Key.SEC_ATTENTION, "Points d’attention", "Requiere atención");
        regFrEs(Key.SLA_NOTE, "Seuil de réponse de l’établissement : {0}", "Umbral de respuesta del centro: {0}");
        regFrEs(Key.ALERT_LEAD_LATE, "Prospects contactés en retard", "Prospectos contactados tarde");
        regFrEs(Key.ALERT_MSG_LATE, "Messages répondus en retard", "Mensajes respondidos tarde");
        regFrEs(Key.ALERT_AWAITING, "Parents en attente d’une réponse", "Familias en espera de respuesta");
        regFrEs(Key.SEC_TARGETS, "Objectifs", "Objetivos");
        regFrEs(Key.COL_ACTUAL, "Réalisé", "Real");
        regFrEs(Key.COL_TARGET, "Objectif", "Objetivo");
        regFrEs(Key.COL_PROGRESS, "Progression", "Progreso");
        regFrEs(Key.BAR_NOT_SET, "non défini", "sin definir");
        regFrEs(Key.SEC_SALES, "Classement des conseillers", "Clasificación de asesores");
        regFrEs(Key.SALES_EMPTY, "Aucun conseiller commercial sur cette période.", "No hay asesores comerciales en este período.");
        regFrEs(Key.COL_STAFF, "Collaborateur", "Empleado");
        regFrEs(Key.COL_WON, "Conclus", "Cerrados");
        regFrEs(Key.COL_CONVERT, "Conversion", "Conversión");
        regFrEs(Key.COL_RESPONSE, "Réponse", "Respuesta");
        regFrEs(Key.COL_SLA_LATE, "Hors SLA", "Fuera de SLA");
        regFrEs(Key.SEC_TREND, "Chiffre d’affaires des {0} derniers mois", "Ingresos de los últimos {0} meses");
        regFrEs(Key.COL_MONTH, "Mois", "Mes");
        regFrEs(Key.COL_LEAD, "Prospects", "Prospectos");
        regFrEs(Key.METRIC_WON, "Prospects conclus", "Prospectos cerrados");
        regFrEs(Key.FOOTER, "Généré automatiquement par MoovPark · {0}", "Generado automáticamente por MoovPark · {0}");
        regFrEs(Key.MIN_SUFFIX, "min", "min");
        verifyComplete();
    }

    private static void regFrEs(Key key, String fr, String es) {
        FR.put(key, fr);
        ES.put(key, es);
    }

    private static void verifyComplete() {
        BY_LANG.forEach((lang, table) -> {
            if (table.size() != Key.values().length) {
                throw new IllegalStateException("School report translations incomplete for " + lang);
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
