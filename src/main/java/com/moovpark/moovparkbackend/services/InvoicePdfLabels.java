package com.moovpark.moovparkbackend.services;

import java.util.HashMap;
import java.util.Map;

/**
 * Nhãn của biên lai / hoá đơn thu tiền PDF theo ngôn ngữ người nhận. Ngôn ngữ lạ hoặc thiếu nhãn → tiếng Anh.
 *
 * <p>WHY mảng song song thay vì {@code Map.entry} từng dòng? Tám ngôn ngữ x ~34 nhãn; bảng dạng cột giúp dịch viên
 * đối chiếu từng nhãn giữa các ngôn ngữ. Khối {@code static} kiểm độ dài để lệch cột là lỗi ngay lúc nạp class,
 * không phải là một nhãn sai lặng lẽ trên chứng từ tiền.</p>
 */
final class InvoicePdfLabels {

    private InvoicePdfLabels() {}

    private static final String[] KEYS = {
            "receipt", "number", "issuedOn", "status", "student", "amount", "method", "reference",
            "note", "buyer", "company", "taxCode", "address", "email", "einvoiceStatus", "einvoiceNumber", "total",
            "notice", "tel", "sCONFIRMED", "sPENDING", "sUPLOADED", "sREJECTED", "sCANCELLED", "mCASH",
            "mBANK_TRANSFER", "mPOINTS", "mTUITION_CREDIT", "eNONE", "ePENDING", "eISSUED", "eFAILED"};

    private static final Map<String, Map<String, String>> BY_LANG = new HashMap<>();

    static {
        put("en", "Payment receipt", "No.", "Date", "Status", "Student", "Amount", "Payment method",
                "Reference", "Note", "Buyer (for VAT invoice)", "Company", "Tax code", "Address", "Invoice email",
                "E-invoice status", "E-invoice number", "Total paid",
                "This is a payment receipt, not a VAT e-invoice. If an e-invoice has been issued, its number is shown above.",
                "Tel", "Paid", "Awaiting payment", "Proof uploaded", "Rejected", "Cancelled", "Cash", "Bank transfer",
                "Points", "Tuition credit", "Not requested", "Requested, pending", "Issued", "Failed");
        put("vi", "Biên lai thu tiền", "Số", "Ngày", "Trạng thái", "Học viên", "Số tiền",
                "Hình thức thanh toán", "Mã tham chiếu", "Ghi chú", "Người mua (xuất hoá đơn VAT)", "Công ty", "Mã số thuế",
                "Địa chỉ", "Email nhận hoá đơn", "Trạng thái hoá đơn điện tử", "Số hoá đơn điện tử", "Tổng đã thanh toán",
                "Đây là biên lai thu tiền, không phải hoá đơn điện tử VAT. Nếu đã phát hành hoá đơn điện tử, số hoá đơn hiện ở phần trên.",
                "ĐT", "Đã thanh toán", "Chờ thanh toán", "Đã gửi minh chứng", "Bị từ chối", "Đã huỷ", "Tiền mặt",
                "Chuyển khoản", "Điểm", "Tín dụng học phí", "Không yêu cầu", "Đã yêu cầu, chờ xử lý", "Đã phát hành", "Lỗi");
        put("zh", "付款收据", "编号", "日期", "状态", "学员", "金额", "付款方式", "参考号", "备注",
                "购买方（开具增值税发票）", "公司", "税号", "地址", "发票邮箱", "电子发票状态", "电子发票号码", "实付合计",
                "本单为付款收据，不是增值税电子发票。如已开具电子发票，号码显示在上方。",
                "电话", "已付款", "待付款", "已上传凭证", "已拒绝", "已取消", "现金", "银行转账", "积分", "学费余额", "未申请",
                "已申请，待处理", "已开具", "失败");
        put("th", "ใบเสร็จรับเงิน", "เลขที่", "วันที่", "สถานะ", "นักเรียน", "จำนวนเงิน",
                "วิธีชำระเงิน", "เลขอ้างอิง", "หมายเหตุ", "ผู้ซื้อ (สำหรับใบกำกับภาษี)", "บริษัท", "เลขประจำตัวผู้เสียภาษี",
                "ที่อยู่", "อีเมลรับใบกำกับภาษี", "สถานะใบกำกับภาษีอิเล็กทรอนิกส์", "เลขที่ใบกำกับภาษีอิเล็กทรอนิกส์",
                "ยอดชำระรวม",
                "เอกสารนี้เป็นใบเสร็จรับเงิน ไม่ใช่ใบกำกับภาษีอิเล็กทรอนิกส์ หากออกใบกำกับภาษีแล้ว เลขที่จะแสดงด้านบน",
                "โทร", "ชำระแล้ว", "รอชำระเงิน", "อัปโหลดหลักฐานแล้ว", "ถูกปฏิเสธ", "ยกเลิกแล้ว", "เงินสด", "โอนเงิน",
                "คะแนน", "เครดิตค่าเล่าเรียน", "ไม่ได้ขอ", "ขอแล้ว รอดำเนินการ", "ออกแล้ว", "ล้มเหลว");
        put("id", "Kuitansi pembayaran", "No.", "Tanggal", "Status", "Siswa", "Jumlah",
                "Metode pembayaran", "Referensi", "Catatan", "Pembeli (untuk faktur PPN)", "Perusahaan", "NPWP", "Alamat",
                "Email faktur", "Status e-faktur", "Nomor e-faktur", "Total dibayar",
                "Ini adalah kuitansi pembayaran, bukan e-faktur PPN. Jika e-faktur sudah diterbitkan, nomornya tampil di atas.",
                "Telp", "Lunas", "Menunggu pembayaran", "Bukti diunggah", "Ditolak", "Dibatalkan", "Tunai", "Transfer bank",
                "Poin", "Kredit biaya belajar", "Tidak diminta", "Diminta, menunggu", "Diterbitkan", "Gagal");
        put("ms", "Resit pembayaran", "No.", "Tarikh", "Status", "Pelajar", "Jumlah",
                "Kaedah pembayaran", "Rujukan", "Catatan", "Pembeli (untuk invois cukai)", "Syarikat", "No. cukai", "Alamat",
                "E-mel invois", "Status e-invois", "Nombor e-invois", "Jumlah dibayar",
                "Ini ialah resit pembayaran, bukan e-invois cukai. Jika e-invois telah dikeluarkan, nombornya dipaparkan di atas.",
                "Tel", "Telah dibayar", "Menunggu bayaran", "Bukti dimuat naik", "Ditolak", "Dibatalkan", "Tunai",
                "Pindahan bank", "Mata", "Kredit yuran", "Tidak diminta", "Diminta, menunggu", "Dikeluarkan", "Gagal");
        put("fr", "Reçu de paiement", "N°", "Date", "Statut", "Élève", "Montant",
                "Mode de paiement", "Référence", "Note", "Acheteur (pour facture TVA)", "Société", "N° fiscal", "Adresse",
                "E-mail de facturation", "Statut de la facture électronique", "N° de facture électronique", "Total payé",
                "Ceci est un reçu de paiement, pas une facture électronique TVA. Si une facture électronique a été émise, son numéro figure ci-dessus.",
                "Tél", "Payé", "En attente de paiement", "Justificatif envoyé", "Refusé", "Annulé", "Espèces",
                "Virement bancaire", "Points", "Crédit de scolarité", "Non demandée", "Demandée, en attente", "Émise", "Échec");
        put("es", "Recibo de pago", "N.º", "Fecha", "Estado", "Estudiante", "Importe",
                "Método de pago", "Referencia", "Nota", "Comprador (para factura con IVA)", "Empresa", "NIF", "Dirección",
                "Correo de facturación", "Estado de la factura electrónica", "N.º de factura electrónica", "Total pagado",
                "Este es un recibo de pago, no una factura electrónica con IVA. Si se emitió una factura electrónica, su número aparece arriba.",
                "Tel", "Pagado", "Pendiente de pago", "Comprobante subido", "Rechazado", "Cancelado", "Efectivo",
                "Transferencia bancaria", "Puntos", "Crédito de matrícula", "No solicitada", "Solicitada, pendiente", "Emitida",
                "Fallida");
    }

    private static void put(String lang, String... values) {
        if (values.length != KEYS.length) {
            throw new IllegalStateException("InvoicePdfLabels." + lang + " has " + values.length + " labels, expected " + KEYS.length);
        }
        Map<String, String> m = new HashMap<>();
        for (int i = 0; i < KEYS.length; i++) m.put(KEYS[i], values[i]);
        BY_LANG.put(lang, m);
    }

    /** Nhãn của một ngôn ngữ (mã 2 ký tự hoặc tag đầy đủ như {@code vi-VN}); không có thì tiếng Anh. */
    static Map<String, String> of(String lang) {
        String code = lang == null ? "en" : lang.trim().toLowerCase().replace('_', '-');
        int dash = code.indexOf('-');
        if (dash > 0) code = code.substring(0, dash);
        return BY_LANG.getOrDefault(code, BY_LANG.get("en"));
    }
}
