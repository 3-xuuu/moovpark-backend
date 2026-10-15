package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * Biên nhận PDF khổ 80mm tải từ app khách (docs/WALLET_RECEIPTS_VAT_PLAN.md §6 Đợt C / F).
 *
 * <p><b>WHY theo ngôn ngữ của KHÁCH ({@code lang}) chứ không theo nhân viên:</b> tờ in ở quầy đã theo ngôn ngữ nhân
 * viên; bản PDF khách tự tải về phải đọc được bằng ngôn ngữ app của khách.</p>
 *
 * <p><b>WHY không tính tiền / thuế ở đây:</b> mọi số lấy nguyên từ {@link PointReceiptService.ReceiptView} do máy chủ
 * dựng, để PDF luôn khớp biên nhận in và bảng kê kế toán.</p>
 */
@Service
@RequiredArgsConstructor
public class PointReceiptPdfService {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final PdfRenderSupport pdf;

    public byte[] render(PointReceiptService.ReceiptView receipt, String lang) {
        return pdf.toPdf(html(receipt, lang), "point receipt", null);
    }

    /** Tách riêng để test kiểm nội dung (escape, dòng thuế, ngôn ngữ) mà không cần dựng PDF. */
    String html(PointReceiptService.ReceiptView r, String lang) {
        Map<String, String> l = PointReceiptLabels.of(lang);
        boolean topup = "TOPUP".equals(r.kind());
        boolean gift = "GIFT".equals(r.kind());
        boolean hasVat = r.vatRate() != null && r.vatAmount() != null;
        String title = topup ? l.get("topupTitle") : gift ? l.get("giftTitle") : l.get("spendTitle");

        StringBuilder rows = new StringBuilder();
        for (var line : r.lines()) {
            // Tuỳ chọn + ghi chú in nhỏ ngay dưới tên món để khách đối chiếu với ly / phần đã nhận.
            StringBuilder detail = new StringBuilder();
            for (String option : line.options()) detail.append("<br/><small>+ ").append(esc(option)).append("</small>");
            if (line.note() != null) detail.append("<br/><small>* ").append(esc(line.note())).append("</small>");
            rows.append("<tr><td>").append(esc(line.name())).append(line.quantity() > 1 ? " x" + line.quantity() : "")
                    .append(detail).append("</td><td class='n'>").append(line.totalPoints()).append("</td></tr>");
        }

        StringBuilder totals = new StringBuilder();
        if (topup) {
            if (hasVat) {
                totals.append(kv(l.get("netAmount"), money(r.netAmount(), r.currency(), lang)))
                        .append(kv(l.get("vatRate"), r.vatRate().stripTrailingZeros().toPlainString() + "%"))
                        .append(kv(l.get("vatAmount"), money(r.vatAmount(), r.currency(), lang)));
            }
            totals.append(kv(l.get("amountPaid"), money(r.totalMoney(), r.currency(), lang), true))
                    .append(kv(l.get("points") + " +", r.totalPoints() + " " + r.unitName(), false));
        } else {
            totals.append(kv(gift ? l.get("spentReward") : l.get("spent"), r.totalPoints() + " " + r.unitName(), true));
        }
        if (r.balanceAfter() != null) {
            totals.append(kv(gift ? l.get("balanceLeftReward") : l.get("balanceLeft"), r.balanceAfter() + " " + r.unitName(), true));
        }

        String noteText = switch (r.noteCode() == null ? "" : r.noteCode()) {
            case "VAT_AT_TOPUP" -> l.get("noteVatAtTopup");
            case "PROMOTION_GIFT" -> l.get("notePromotionGift");
            default -> hasVat ? l.get("noteVatOnTopup") : l.get("noteMoneyReceipt");
        };
        String company = "";
        if (topup && r.companyInvoice() != null && r.companyInvoice().requested()) {
            company = "<div class='s c'>" + esc("ISSUED".equals(r.companyInvoice().status()) && r.companyInvoice().number() != null
                    ? l.get("companyIssued").replace("{number}", r.companyInvoice().number()) : l.get("companyRequested")) + "</div>";
        }

        var seller = r.seller();
        return """
                <html><head><style>
                @page{size:80mm auto;margin:5mm}
                body{font-family:'DejaVu Sans';font-size:9.5pt;color:#111}
                h1{text-align:center;font-size:13pt;margin:2mm 0}
                .c{text-align:center}.s{font-size:8pt;color:#444}.b{font-weight:bold}
                .banner{border:1px solid #111;text-align:center;font-weight:bold;padding:1mm;margin:1mm 0}
                .hr{border-top:1px dashed #888;margin:2mm 0}
                table{width:100%%;border-collapse:collapse}
                td{padding:1mm 0;vertical-align:top}td.n{text-align:right;white-space:nowrap;padding-left:3mm}
                .kv{width:100%%}.kv td:last-child{text-align:right}
                </style></head><body>
                %s%s
                <div class='c b'>%s</div>%s%s%s
                <div class='hr'></div><h1>%s</h1><div class='c b'>%s</div><div class='hr'></div>
                <table class='kv'>%s%s%s%s%s%s</table>
                <div class='hr'></div>
                <table>%s</table>
                <div class='hr'></div>
                <table class='kv'>%s</table>
                <div class='hr'></div>
                <div class='c s'>%s</div>%s%s
                </body></html>
                """.formatted(
                r.copy() ? "<div class='banner'>" + esc(l.get("copy")) + "</div>" : "",
                "VOIDED".equals(r.status()) ? "<div class='banner'>" + esc(l.get("voided")) + "</div>" : "",
                esc(seller.legalName()),
                seller.taxCode() != null ? "<div class='c s'>" + esc(l.get("taxCode")) + ": " + esc(seller.taxCode()) + "</div>" : "",
                seller.address() != null ? "<div class='c s'>" + esc(seller.address()) + "</div>" : "",
                seller.phone() != null ? "<div class='c s'>" + esc(l.get("phone")) + ": " + esc(seller.phone()) + "</div>" : "",
                esc(title), esc(r.receiptNo()),
                row(l.get("time"), r.issuedAt() != null ? TIME.format(r.issuedAt()) : null),
                row(l.get("counter"), r.counter()),
                row(l.get("staff"), r.staff()),
                row(l.get("customer"), r.customer()),
                topup ? row(l.get("package"), r.packageName()) : "",
                topup ? row(l.get("payment"), payment(r.paymentMethod(), l)) : "",
                rows, totals,
                esc(noteText), company,
                seller.receiptFooter() != null ? "<div class='c s'>" + esc(seller.receiptFooter()) + "</div>" : "");
    }

    private static String row(String label, String value) {
        return value == null || value.isBlank() ? "" : "<tr><td>" + esc(label) + "</td><td>" + esc(value) + "</td></tr>";
    }

    private static String kv(String label, String value) { return kv(label, value, false); }

    private static String kv(String label, String value, boolean bold) {
        String open = bold ? "<b>" : "", close = bold ? "</b>" : "";
        return "<tr><td>" + open + esc(label) + close + "</td><td>" + open + esc(value) + close + "</td></tr>";
    }

    private static String payment(String method, Map<String, String> l) {
        if (method == null) return null;
        return switch (method) {
            case "CASH" -> l.get("cash");
            case "BANK_TRANSFER" -> l.get("transfer");
            case "GATEWAY" -> l.get("gateway");
            case "CREDIT" -> l.get("credit");
            default -> method;
        };
    }

    /** Tiền theo định dạng của ngôn ngữ khách; mã tiền tệ lạ thì in số thường kèm mã. */
    private static String money(BigDecimal amount, String currency, String lang) {
        if (amount == null) return null;
        try {
            NumberFormat f = NumberFormat.getCurrencyInstance(Locale.forLanguageTag(lang == null || lang.isBlank() ? "en" : lang));
            f.setCurrency(Currency.getInstance(currency));
            return f.format(amount);
        } catch (IllegalArgumentException ex) {
            return amount.toPlainString() + " " + currency;
        }
    }
}
