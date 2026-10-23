package com.moovpark.moovparkbackend.utils;

import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dịch tập trung cho phiếu lương PDF ({@code PayrollServiceImpl}).
 *
 * <p>Cùng phong cách {@link SchoolReportI18n}: bảng hằng Java, key type-safe qua enum,
 * greppable, KHÔNG dùng MessageSource (PDF render ngoài request scope). Service lo
 * trình bày HTML; bản dịch là dữ liệu thuần tách riêng để thêm/sửa ngôn ngữ không
 * đụng logic layout.</p>
 */
public final class PayrollI18n {

    private PayrollI18n() {}

    /** Fallback cho mã ngôn ngữ không được sản phẩm hỗ trợ. */
    private static final String FALLBACK = "en";

    public enum Key {
        BANNER, PERIOD_PREFIX,
        SEC_STAFF_INFO, LBL_FULL_NAME, LBL_POSITION, LBL_EMAIL, LBL_PHONE,
        SEC_ITEMS, COL_ITEM, COL_TYPE, COL_NOTE, COL_AMOUNT,
        GRP_EARNINGS, GRP_DEDUCTIONS, TOTAL_EARNINGS, TOTAL_DEDUCTIONS, NET_PAY, EMPTY_GROUP,
        ITEM_BASE, ITEM_ALLOWANCE, ITEM_COMMISSION, ITEM_BONUS, ITEM_DEDUCTION, ITEM_ADJUSTMENT, ITEM_PAY_ADVANCE,
        STATUS_DRAFT, STATUS_LOCKED, STATUS_APPROVED, STATUS_PAID,
        SIGN_PREPARER, SIGN_RECEIVER, SIGN_HINT, FOOTER, PHONE_PREFIX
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
        reg(Key.BANNER, "PHIẾU LƯƠNG", "PAYSLIP", "工资单", "สลิปเงินเดือน", "SLIP GAJI", "PENYATA GAJI");
        reg(Key.PERIOD_PREFIX, "Kỳ", "Period", "周期", "งวด", "Periode", "Tempoh");

        reg(Key.SEC_STAFF_INFO, "Thông tin nhân sự", "Staff information", "员工信息", "ข้อมูลพนักงาน", "Informasi staf", "Maklumat kakitangan");
        reg(Key.LBL_FULL_NAME, "Họ và tên", "Full name", "姓名", "ชื่อ-นามสกุล", "Nama lengkap", "Nama penuh");
        reg(Key.LBL_POSITION, "Chức danh", "Position", "职位", "ตำแหน่ง", "Jabatan", "Jawatan");
        reg(Key.LBL_EMAIL, "Email", "Email", "邮箱", "อีเมล", "Email", "E-mel");
        reg(Key.LBL_PHONE, "Điện thoại", "Phone", "电话", "โทรศัพท์", "Telepon", "Telefon");

        reg(Key.SEC_ITEMS, "Chi tiết khoản mục", "Item details", "项目明细", "รายละเอียดรายการ", "Detail item", "Butiran item");
        reg(Key.COL_ITEM, "Khoản mục", "Item", "项目", "รายการ", "Item", "Item");
        reg(Key.COL_TYPE, "Loại", "Type", "类型", "ประเภท", "Jenis", "Jenis");
        reg(Key.COL_NOTE, "Ghi chú", "Note", "备注", "หมายเหตุ", "Catatan", "Nota");
        reg(Key.COL_AMOUNT, "Số tiền", "Amount", "金额", "จำนวนเงิน", "Jumlah", "Jumlah");

        reg(Key.GRP_EARNINGS, "Thu nhập", "Earnings", "收入", "รายรับ", "Pendapatan", "Pendapatan");
        reg(Key.GRP_DEDUCTIONS, "Khấu trừ", "Deductions", "扣除", "รายการหัก", "Potongan", "Potongan");
        reg(Key.TOTAL_EARNINGS, "Tổng thu nhập", "Total earnings", "收入合计", "รวมรายรับ", "Total pendapatan", "Jumlah pendapatan");
        reg(Key.TOTAL_DEDUCTIONS, "Tổng khấu trừ", "Total deductions", "扣除合计", "รวมรายการหัก", "Total potongan", "Jumlah potongan");
        reg(Key.NET_PAY, "THỰC NHẬN", "NET PAY", "实发工资", "ยอดรับสุทธิ", "GAJI BERSIH", "GAJI BERSIH");
        reg(Key.EMPTY_GROUP, "Không có khoản mục.", "No items.", "暂无项目。", "ไม่มีรายการ", "Tidak ada item.", "Tiada item.");

        reg(Key.ITEM_BASE, "Lương cơ bản", "Base salary", "基本工资", "เงินเดือนพื้นฐาน", "Gaji pokok", "Gaji asas");
        reg(Key.ITEM_ALLOWANCE, "Phụ cấp", "Allowance", "津贴", "เบี้ยเลี้ยง", "Tunjangan", "Elaun");
        reg(Key.ITEM_COMMISSION, "Hoa hồng", "Commission", "提成", "ค่าคอมมิชชั่น", "Komisi", "Komisen");
        reg(Key.ITEM_BONUS, "Thưởng", "Bonus", "奖金", "โบนัส", "Bonus", "Bonus");
        reg(Key.ITEM_DEDUCTION, "Khấu trừ", "Deduction", "扣款", "รายการหัก", "Potongan", "Potongan");
        reg(Key.ITEM_ADJUSTMENT, "Điều chỉnh", "Adjustment", "调整", "การปรับปรุง", "Penyesuaian", "Pelarasan");
        reg(Key.ITEM_PAY_ADVANCE, "Đã ứng trước", "Paid in advance", "已预支", "เบิกล่วงหน้าแล้ว", "Sudah dibayar di muka", "Telah didahulukan");

        reg(Key.STATUS_DRAFT, "Nháp", "Draft", "草稿", "ฉบับร่าง", "Draf", "Draf");
        reg(Key.STATUS_LOCKED, "Đã khoá", "Locked", "已锁定", "ล็อกแล้ว", "Terkunci", "Dikunci");
        reg(Key.STATUS_APPROVED, "Đã duyệt", "Approved", "已批准", "อนุมัติแล้ว", "Disetujui", "Diluluskan");
        reg(Key.STATUS_PAID, "Đã chi", "Paid", "已发放", "จ่ายแล้ว", "Dibayar", "Dibayar");

        reg(Key.SIGN_PREPARER, "Người lập phiếu", "Prepared by", "制单人", "ผู้จัดทำ", "Dibuat oleh", "Disediakan oleh");
        reg(Key.SIGN_RECEIVER, "Người nhận", "Received by", "领款人", "ผู้รับ", "Diterima oleh", "Diterima oleh");
        reg(Key.SIGN_HINT, "(Ký, ghi rõ họ tên)", "(Signature & full name)", "（签名及姓名）", "(ลงชื่อและชื่อเต็ม)", "(Tanda tangan & nama lengkap)", "(Tandatangan & nama penuh)");
        reg(Key.FOOTER, "Phiếu lương phát hành tự động từ hệ thống MoovPark — không cần đóng dấu.",
                "This payslip is generated automatically by MoovPark — no stamp required.",
                "本工资单由 MoovPark 系统自动生成，无需盖章。",
                "สลิปเงินเดือนนี้สร้างขึ้นอัตโนมัติโดยระบบ MoovPark — ไม่ต้องประทับตรา",
                "Slip gaji ini dibuat otomatis oleh sistem MoovPark — tidak perlu stempel.",
                "Penyata gaji ini dijana secara automatik oleh sistem MoovPark — tiada cap diperlukan.");
        reg(Key.PHONE_PREFIX, "ĐT:", "Tel:", "电话：", "โทร:", "Tel:", "Tel:");

        regFrEs(Key.BANNER, "BULLETIN DE PAIE", "NÓMINA");
        regFrEs(Key.PERIOD_PREFIX, "Période", "Período");
        regFrEs(Key.SEC_STAFF_INFO, "Informations du salarié", "Información del empleado");
        regFrEs(Key.LBL_FULL_NAME, "Nom complet", "Nombre completo");
        regFrEs(Key.LBL_POSITION, "Poste", "Cargo");
        regFrEs(Key.LBL_EMAIL, "E-mail", "Correo electrónico");
        regFrEs(Key.LBL_PHONE, "Téléphone", "Teléfono");
        regFrEs(Key.SEC_ITEMS, "Détail des éléments", "Detalle de conceptos");
        regFrEs(Key.COL_ITEM, "Élément", "Concepto");
        regFrEs(Key.COL_TYPE, "Type", "Tipo");
        regFrEs(Key.COL_NOTE, "Note", "Nota");
        regFrEs(Key.COL_AMOUNT, "Montant", "Importe");
        regFrEs(Key.GRP_EARNINGS, "Rémunération", "Devengos");
        regFrEs(Key.GRP_DEDUCTIONS, "Retenues", "Deducciones");
        regFrEs(Key.TOTAL_EARNINGS, "Total rémunération", "Total devengado");
        regFrEs(Key.TOTAL_DEDUCTIONS, "Total retenues", "Total deducciones");
        regFrEs(Key.NET_PAY, "NET À PAYER", "NETO A PAGAR");
        regFrEs(Key.EMPTY_GROUP, "Aucun élément.", "No hay conceptos.");
        regFrEs(Key.ITEM_BASE, "Salaire de base", "Salario base");
        regFrEs(Key.ITEM_ALLOWANCE, "Indemnité", "Complemento");
        regFrEs(Key.ITEM_COMMISSION, "Commission", "Comisión");
        regFrEs(Key.ITEM_BONUS, "Prime", "Bonificación");
        regFrEs(Key.ITEM_DEDUCTION, "Retenue", "Deducción");
        regFrEs(Key.ITEM_ADJUSTMENT, "Ajustement", "Ajuste");
        regFrEs(Key.ITEM_PAY_ADVANCE, "Déjà avancé", "Ya adelantado");
        regFrEs(Key.STATUS_DRAFT, "Brouillon", "Borrador");
        regFrEs(Key.STATUS_LOCKED, "Verrouillé", "Bloqueado");
        regFrEs(Key.STATUS_APPROVED, "Approuvé", "Aprobado");
        regFrEs(Key.STATUS_PAID, "Payé", "Pagado");
        regFrEs(Key.SIGN_PREPARER, "Établi par", "Elaborado por");
        regFrEs(Key.SIGN_RECEIVER, "Reçu par", "Recibido por");
        regFrEs(Key.SIGN_HINT, "(Signature et nom complet)", "(Firma y nombre completo)");
        regFrEs(Key.FOOTER,
                "Ce bulletin de paie est généré automatiquement par MoovPark — aucun cachet requis.",
                "Esta nómina ha sido generada automáticamente por MoovPark; no requiere sello.");
        regFrEs(Key.PHONE_PREFIX, "Tél. :", "Tel.:");
        verifyComplete();
    }

    private static void regFrEs(Key key, String fr, String es) {
        FR.put(key, fr);
        ES.put(key, es);
    }

    private static void verifyComplete() {
        BY_LANG.forEach((lang, table) -> {
            if (table.size() != Key.values().length) {
                throw new IllegalStateException("Payroll translations incomplete for " + lang);
            }
        });
    }

    /** Lấy text dịch theo lang. Fallback: bảng(lang) → bảng(FALLBACK). */
    public static String t(String lang, Key key) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String v = table.get(key);
        return v != null ? v : BY_LANG.get(FALLBACK).get(key);
    }

    public static String itemTypeLabel(String lang, com.moovpark.moovparkbackend.models.enums.PayrollItemType type) {
        return switch (type) {
            case BASE -> t(lang, Key.ITEM_BASE);
            case ALLOWANCE -> t(lang, Key.ITEM_ALLOWANCE);
            case COMMISSION -> t(lang, Key.ITEM_COMMISSION);
            case BONUS -> t(lang, Key.ITEM_BONUS);
            case DEDUCTION -> t(lang, Key.ITEM_DEDUCTION);
            case ADJUSTMENT -> t(lang, Key.ITEM_ADJUSTMENT);
        };
    }

    public static String statusLabel(String lang, com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus status) {
        if (status == null) return "";
        return switch (status) {
            case DRAFT -> t(lang, Key.STATUS_DRAFT);
            case LOCKED -> t(lang, Key.STATUS_LOCKED);
            case APPROVED -> t(lang, Key.STATUS_APPROVED);
            case PAID -> t(lang, Key.STATUS_PAID);
        };
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        int separator = l.indexOf('-');
        if (separator > 0) l = l.substring(0, separator);
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
