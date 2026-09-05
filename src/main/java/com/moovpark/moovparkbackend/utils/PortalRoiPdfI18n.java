package com.moovpark.moovparkbackend.utils;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Fixed labels used by the investor ROI PDF. Scenario names remain user-authored text. */
public final class PortalRoiPdfI18n {
    private PortalRoiPdfI18n() {}

    public enum Key {
        TITLE, ASSUMPTION_VERSION, APPROVED, DRAFT, DISCLAIMER, INVESTOR, GENERATED,
        CONSERVATIVE, BASE, UPSIDE, TOTAL_CAPEX, MONTHLY_REVENUE, MONTHLY_OPEX,
        NET_PROFIT, PROFIT_MARGIN, BREAKEVEN_MONTHS, STAFF_COST_SAVED_ANNUAL,
        AFFILIATE_REVENUE_ANNUAL, PLATFORM_FEE_ANNUAL, NET_ANNUAL_BENEFIT,
        ONE_TIME_LICENSING_FEE, MONTHS, OVER_60_MONTHS
    }

    private static final Map<String, Map<Key, String>> TABLES = new HashMap<>();

    static {
        register("en", "MoovPark ROI Scenario", "Assumption v%s", "Approved assumptions", "Draft assumptions — for discussion only", "Projections are estimates, not a guarantee of financial performance.", "Investor", "Generated", "Conservative", "Base", "Upside", "Total capital expenditure", "Monthly revenue", "Monthly operating expenses", "Net monthly profit", "Profit margin", "Breakeven period", "Annual staff cost savings", "Annual affiliate revenue", "Annual platform fee", "Net annual benefit", "One-time licensing fee", "months", "More than 60 months");
        register("vi", "Kịch bản ROI MoovPark", "Bộ giả định phiên bản %s", "Giả định đã được phê duyệt", "Giả định dự thảo — chỉ dùng để thảo luận", "Các dự báo chỉ là ước tính, không bảo đảm hiệu quả tài chính.", "Nhà đầu tư", "Ngày tạo", "Thận trọng", "Cơ sở", "Tăng trưởng", "Tổng vốn đầu tư", "Doanh thu hàng tháng", "Chi phí vận hành hàng tháng", "Lợi nhuận ròng hàng tháng", "Biên lợi nhuận", "Thời gian hoàn vốn", "Tiết kiệm chi phí nhân sự hàng năm", "Doanh thu liên kết hàng năm", "Phí nền tảng hàng năm", "Lợi ích ròng hàng năm", "Phí cấp phép một lần", "tháng", "Trên 60 tháng");
        register("zh", "MoovPark 投资回报情景", "假设版本 %s", "已批准的假设", "草案假设 — 仅供讨论", "预测仅为估算，不保证财务表现。", "投资者", "生成时间", "保守", "基准", "乐观", "总资本支出", "月收入", "月运营支出", "月净利润", "利润率", "回本周期", "年度人员成本节省", "年度推广收入", "年度平台费", "年度净收益", "一次性许可费", "个月", "超过 60 个月");
        register("th", "สถานการณ์ ROI ของ MoovPark", "สมมติฐานเวอร์ชัน %s", "สมมติฐานที่อนุมัติแล้ว", "สมมติฐานฉบับร่าง — สำหรับการหารือเท่านั้น", "ประมาณการนี้เป็นเพียงการประเมิน ไม่ใช่การรับประกันผลประกอบการทางการเงิน", "นักลงทุน", "สร้างเมื่อ", "ระมัดระวัง", "พื้นฐาน", "เติบโต", "เงินลงทุนรวม", "รายได้ต่อเดือน", "ค่าใช้จ่ายดำเนินงานต่อเดือน", "กำไรสุทธิต่อเดือน", "อัตรากำไร", "ระยะเวลาคืนทุน", "ประหยัดต้นทุนบุคลากรต่อปี", "รายได้พันธมิตรต่อปี", "ค่าธรรมเนียมแพลตฟอร์มต่อปี", "ผลประโยชน์สุทธิต่อปี", "ค่าลิขสิทธิ์ครั้งเดียว", "เดือน", "มากกว่า 60 เดือน");
        register("id", "Skenario ROI MoovPark", "Asumsi versi %s", "Asumsi telah disetujui", "Draf asumsi — hanya untuk diskusi", "Proyeksi hanyalah estimasi, bukan jaminan kinerja keuangan.", "Investor", "Dibuat", "Konservatif", "Dasar", "Optimistis", "Total belanja modal", "Pendapatan bulanan", "Biaya operasional bulanan", "Laba bersih bulanan", "Margin laba", "Periode balik modal", "Penghematan biaya staf tahunan", "Pendapatan afiliasi tahunan", "Biaya platform tahunan", "Manfaat bersih tahunan", "Biaya lisensi satu kali", "bulan", "Lebih dari 60 bulan");
        register("ms", "Senario ROI MoovPark", "Andaian versi %s", "Andaian telah diluluskan", "Draf andaian — untuk perbincangan sahaja", "Unjuran hanyalah anggaran, bukan jaminan prestasi kewangan.", "Pelabur", "Dijana", "Konservatif", "Asas", "Optimistik", "Jumlah perbelanjaan modal", "Hasil bulanan", "Kos operasi bulanan", "Untung bersih bulanan", "Margin untung", "Tempoh pulang modal", "Penjimatan kos kakitangan tahunan", "Hasil ahli gabungan tahunan", "Yuran platform tahunan", "Manfaat bersih tahunan", "Yuran lesen sekali bayar", "bulan", "Lebih daripada 60 bulan");
        register("fr", "Scénario de ROI MoovPark", "Hypothèses version %s", "Hypothèses approuvées", "Projet d’hypothèses — pour discussion uniquement", "Les projections sont des estimations et ne garantissent pas les performances financières.", "Investisseur", "Généré le", "Prudent", "Central", "Optimiste", "Investissement total", "Chiffre d’affaires mensuel", "Charges d’exploitation mensuelles", "Bénéfice net mensuel", "Marge bénéficiaire", "Délai de rentabilité", "Économies annuelles de personnel", "Revenus d’affiliation annuels", "Frais de plateforme annuels", "Bénéfice net annuel", "Frais de licence uniques", "mois", "Plus de 60 mois");
        register("es", "Escenario de ROI de MoovPark", "Supuestos versión %s", "Supuestos aprobados", "Borrador de supuestos — solo para discusión", "Las proyecciones son estimaciones y no garantizan el rendimiento financiero.", "Inversor", "Generado", "Conservador", "Base", "Optimista", "Inversión total", "Ingresos mensuales", "Gastos operativos mensuales", "Beneficio neto mensual", "Margen de beneficio", "Plazo de recuperación", "Ahorro anual en personal", "Ingresos anuales por afiliación", "Tarifa anual de plataforma", "Beneficio neto anual", "Tarifa única de licencia", "meses", "Más de 60 meses");
    }

    private static void register(String lang, String... values) {
        Map<Key, String> table = new EnumMap<>(Key.class);
        Key[] keys = Key.values();
        if (values.length != keys.length) throw new IllegalArgumentException("Invalid ROI translation table: " + lang);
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
