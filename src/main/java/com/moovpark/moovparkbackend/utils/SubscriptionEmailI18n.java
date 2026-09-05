package com.moovpark.moovparkbackend.utils;

import java.text.MessageFormat;
import java.util.EnumMap;
import java.util.Map;

/**
 * Catalog dich cho email "thanh toan subscription thanh cong".
 *
 * WHY tach class rieng (giong {@link StudentImportI18n})?
 *   → EmailServiceImpl lo BUILD HTML; ban dich la DU LIEU thuan. Tach giup them/sua
 *     1 ngon ngu khong dung toi logic mail, va grep toan bo text 1 cho.
 *
 * WHY FALLBACK = "en"?
 *   → Email gui theo COUNTRY cua nguoi mua qua {@link LanguageResolver}, ma
 *     LanguageResolver.DEFAULT_LANG = "en" (brand quoc te). Giu fallback dong nhat
 *     voi resolver → thi truong ngoai cac nuoc target nhan tieng Anh, khong phai tieng Viet.
 *     Toan bo catalog *I18n khac gio cung dung "en" vi ly do nay.
 *
 * WHY MessageFormat cho key co tham so?
 *   → Cho phep dao thu tu tham so theo ngon ngu. CHU Y: template CO {0} PHAI tranh
 *     dau nhay don ('') vi MessageFormat coi '' la escape. O day chi SUBJECT + GREETING
 *     mang tham so → da viet khong dung dau nhay don.
 */
public final class SubscriptionEmailI18n {

    private SubscriptionEmailI18n() {}

    private static final String FALLBACK = "en";

    public enum Key {
        SUBJECT, TITLE, GREETING, INTRO,
        L_ORDER_ID, L_TXN_TYPE, L_PLAN, L_PAID_AT, L_TOTAL,
        TXN_UPGRADE, TXN_TOPUP, PERIOD_YEAR, PERIOD_MONTH,
        CTA_HEADING, CTA_BODY,
        REQ_HEADING, REQ_COMPANY, REQ_TAX, REQ_BODY,
        FOOTER_AUTO, FOOTER_REGARDS, FOOTER_TEAM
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
            "vi", VI, "en", EN, "zh", ZH, "th", TH, "id", ID, "ms", MS,
            "fr", FR, "es", ES);

    private static void reg(Key k, String vi, String en, String zh, String th, String id, String ms) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th); ID.put(k, id); MS.put(k, ms);
    }

    static {
        // ── Subject (param {0}=orderId — KHONG dung dau nhay don) ──
        reg(Key.SUBJECT,
                "MoovPark - Xác nhận thanh toán đơn hàng {0}",
                "MoovPark - Payment confirmation for order {0}",
                "MoovPark - 订单 {0} 付款确认",
                "MoovPark - ยืนยันการชำระเงินคำสั่งซื้อ {0}",
                "MoovPark - Konfirmasi pembayaran pesanan {0}",
                "MoovPark - Pengesahan pembayaran pesanan {0}");
        // KHONG dung emoji: render lech font giua cac mail client, va lam mail giao dich
        // trong thieu nghiem tuc. Xem ghi chu cung chu de o EmailLayout.
        reg(Key.TITLE,
                "Thanh toán thành công", "Payment successful", "付款成功",
                "ชำระเงินสำเร็จ", "Pembayaran berhasil", "Pembayaran berjaya");
        // GREETING (param {0}=name — KHONG dung dau nhay don)
        reg(Key.GREETING,
                "Xin chào {0},", "Hello {0},", "您好 {0}，",
                "เรียน {0},", "Halo {0},", "Salam {0},");
        reg(Key.INTRO,
                "MoovPark xác nhận đơn hàng của bạn đã được thanh toán thành công. Chi tiết đơn hàng:",
                "MoovPark confirms your order has been paid successfully. Order details:",
                "MoovPark 确认您的订单已成功付款。订单详情：",
                "MoovPark ยืนยันว่าคำสั่งซื้อของคุณชำระเงินสำเร็จแล้ว รายละเอียดคำสั่งซื้อ:",
                "MoovPark mengonfirmasi pesanan Anda telah dibayar dengan sukses. Detail pesanan:",
                "MoovPark mengesahkan pesanan anda telah dibayar dengan jayanya. Butiran pesanan:");

        // ── Bang chi tiet ──
        reg(Key.L_ORDER_ID,
                "Mã đơn hàng", "Order ID", "订单号", "หมายเลขคำสั่งซื้อ", "ID Pesanan", "ID Pesanan");
        reg(Key.L_TXN_TYPE,
                "Loại giao dịch", "Transaction type", "交易类型", "ประเภทธุรกรรม", "Jenis transaksi", "Jenis transaksi");
        reg(Key.L_PLAN, "Gói", "Plan", "套餐", "แพ็กเกจ", "Paket", "Pakej");
        reg(Key.L_PAID_AT,
                "Thời điểm thanh toán", "Paid at", "付款时间", "เวลาที่ชำระ", "Waktu pembayaran", "Masa pembayaran");
        reg(Key.L_TOTAL, "Tổng tiền", "Total", "总金额", "ยอดรวม", "Total", "Jumlah");

        reg(Key.TXN_UPGRADE,
                "Nâng cấp gói dịch vụ", "Plan upgrade", "套餐升级",
                "อัปเกรดแพ็กเกจ", "Peningkatan paket", "Naik taraf pakej");
        reg(Key.TXN_TOPUP,
                "Mua thêm slot Partner", "Add Partner slots", "购买合作伙伴名额",
                "ซื้อสิทธิ์ Partner เพิ่ม", "Tambah slot Partner", "Tambah slot Partner");
        reg(Key.PERIOD_YEAR, "1 năm", "1 year", "1 年", "1 ปี", "1 tahun", "1 tahun");
        reg(Key.PERIOD_MONTH, "1 tháng", "1 month", "1 个月", "1 เดือน", "1 bulan", "1 bulan");

        // ── Khoi huong dan: khach CHUA yeu cau xuat hoa don (lam trong dashboard) ──
        reg(Key.CTA_HEADING,
                "Bạn cần xuất hóa đơn VAT?", "Need a VAT invoice?", "需要开具增值税发票吗？",
                "ต้องการใบกำกับภาษีหรือไม่?", "Butuh faktur PPN?", "Perlukan invois VAT?");
        reg(Key.CTA_BODY,
                "Nếu bạn quên cung cấp thông tin xuất hóa đơn khi thanh toán, hãy đăng nhập và vào mục \"Lịch sử mua gói\" trong Dashboard để yêu cầu xuất hóa đơn cho đơn hàng này.",
                "If you forgot to provide invoice details at checkout, log in and go to \"Purchase history\" in your Dashboard to request an invoice for this order.",
                "如果您在付款时忘记提供开票信息，请登录并进入 Dashboard 的“购买记录”为此订单申请发票。",
                "หากคุณลืมกรอกข้อมูลใบกำกับภาษีตอนชำระเงิน กรุณาเข้าสู่ระบบและไปที่ \"ประวัติการซื้อ\" ใน Dashboard เพื่อขอใบกำกับภาษีสำหรับคำสั่งซื้อนี้",
                "Jika Anda lupa memberikan detail faktur saat checkout, masuk dan buka \"Riwayat pembelian\" di Dashboard untuk meminta faktur pesanan ini.",
                "Jika anda terlupa memberikan butiran invois semasa pembayaran, log masuk dan pergi ke \"Sejarah pembelian\" dalam Dashboard untuk meminta invois bagi pesanan ini.");

        // ── Khoi xac nhan: khach DA yeu cau xuat hoa don ──
        reg(Key.REQ_HEADING,
                "Yêu cầu xuất hóa đơn VAT đã được ghi nhận",
                "Your VAT invoice request has been recorded",
                "您的增值税发票申请已登记",
                "บันทึกคำขอใบกำกับภาษีของคุณแล้ว",
                "Permintaan faktur PPN Anda telah dicatat",
                "Permintaan invois VAT anda telah direkodkan");
        reg(Key.REQ_COMPANY, "Công ty", "Company", "公司", "บริษัท", "Perusahaan", "Syarikat");
        reg(Key.REQ_TAX, "Mã số thuế", "Tax code", "税号", "เลขประจำตัวผู้เสียภาษี", "NPWP", "Nombor cukai");
        reg(Key.REQ_BODY,
                "Hóa đơn sẽ được xuất và gửi tới bạn trong thời gian sớm nhất.",
                "The invoice will be issued and sent to you shortly.",
                "发票将尽快开具并发送给您。",
                "ใบกำกับภาษีจะออกและส่งให้คุณโดยเร็วที่สุด",
                "Faktur akan diterbitkan dan dikirim kepada Anda segera.",
                "Invois akan dikeluarkan dan dihantar kepada anda secepat mungkin.");

        // ── Footer ──
        reg(Key.FOOTER_AUTO,
                "Đây là email tự động từ hệ thống MoovPark. Vui lòng không trả lời email này.",
                "This is an automated email from MoovPark. Please do not reply.",
                "这是来自 MoovPark 系统的自动邮件，请勿回复。",
                "นี่เป็นอีเมลอัตโนมัติจากระบบ MoovPark กรุณาอย่าตอบกลับ",
                "Ini email otomatis dari sistem MoovPark. Mohon jangan membalas.",
                "Ini ialah e-mel automatik daripada sistem MoovPark. Sila jangan balas.");
        reg(Key.FOOTER_REGARDS,
                "Trân trọng,", "Best regards,", "此致敬礼，", "ขอแสดงความนับถือ,", "Hormat kami,", "Yang benar,");
        reg(Key.FOOTER_TEAM,
                "Đội ngũ MoovPark", "The MoovPark Team", "MoovPark 团队",
                "ทีมงาน MoovPark", "Tim MoovPark", "Pasukan MoovPark");

        // French and Spanish were added after the original six-locale catalog.
        frEs(Key.SUBJECT, "MoovPark - Confirmation du paiement de la commande {0}", "MoovPark - Confirmación de pago del pedido {0}");
        frEs(Key.TITLE, "Paiement effectué", "Pago realizado");
        frEs(Key.GREETING, "Bonjour {0},", "Hola {0},");
        frEs(Key.INTRO, "MoovPark confirme que votre commande a bien été payée. Détails de la commande :", "MoovPark confirma que su pedido se ha pagado correctamente. Detalles del pedido:");
        frEs(Key.L_ORDER_ID, "Numéro de commande", "Número de pedido");
        frEs(Key.L_TXN_TYPE, "Type de transaction", "Tipo de transacción");
        frEs(Key.L_PLAN, "Offre", "Plan");
        frEs(Key.L_PAID_AT, "Date du paiement", "Fecha de pago");
        frEs(Key.L_TOTAL, "Total", "Total");
        frEs(Key.TXN_UPGRADE, "Mise à niveau de l’offre", "Mejora del plan");
        frEs(Key.TXN_TOPUP, "Ajout de places Partner", "Añadir plazas de Partner");
        frEs(Key.PERIOD_YEAR, "1 an", "1 año");
        frEs(Key.PERIOD_MONTH, "1 mois", "1 mes");
        frEs(Key.CTA_HEADING, "Besoin d’une facture avec TVA ?", "¿Necesita una factura con IVA?");
        frEs(Key.CTA_BODY, "Si vous avez oublié de fournir les informations de facturation lors du paiement, connectez-vous puis ouvrez « Historique des achats » dans votre tableau de bord pour demander la facture de cette commande.", "Si olvidó facilitar los datos de facturación al pagar, inicie sesión y abra «Historial de compras» en su panel para solicitar la factura de este pedido.");
        frEs(Key.REQ_HEADING, "Votre demande de facture avec TVA a été enregistrée", "Se ha registrado su solicitud de factura con IVA");
        frEs(Key.REQ_COMPANY, "Société", "Empresa");
        frEs(Key.REQ_TAX, "Numéro fiscal", "Número fiscal");
        frEs(Key.REQ_BODY, "La facture sera émise et vous sera envoyée prochainement.", "La factura se emitirá y se le enviará en breve.");
        frEs(Key.FOOTER_AUTO, "Ceci est un e-mail automatique de MoovPark. Merci de ne pas y répondre.", "Este es un correo automático de MoovPark. No responda a este mensaje.");
        frEs(Key.FOOTER_REGARDS, "Cordialement,", "Atentamente,");
        frEs(Key.FOOTER_TEAM, "L’équipe MoovPark", "El equipo de MoovPark");
    }

    private static void frEs(Key key, String fr, String es) {
        FR.put(key, fr);
        ES.put(key, es);
    }

    /** Lay text dich theo lang. Fallback: bang(lang) → bang(FALLBACK). */
    public static String t(String lang, Key key, Object... args) {
        Map<Key, String> table = BY_LANG.getOrDefault(normalize(lang), BY_LANG.get(FALLBACK));
        String tpl = table.get(key);
        if (tpl == null) tpl = BY_LANG.get(FALLBACK).get(key);
        return (args == null || args.length == 0) ? tpl : MessageFormat.format(tpl, args);
    }

    private static String normalize(String lang) {
        if (lang == null) return FALLBACK;
        String l = lang.trim().toLowerCase(java.util.Locale.ROOT);
        int separator = l.indexOf('-');
        if (separator > 0) l = l.substring(0, separator);
        return BY_LANG.containsKey(l) ? l : FALLBACK;
    }
}
