package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;
import java.util.Map;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * Biên lai / hoá đơn thu tiền dạng PDF (TC-H-03, TC-C-09). Một mẫu chung cho staff (tải hoá đơn) và phụ huynh (biên lai).
 *
 * <p>Đây là chứng từ thu tiền nội bộ, KHÔNG phải hoá đơn điện tử VAT (số hoá đơn điện tử, nếu đã phát hành, chỉ được in
 * lại ở đây). HTML phải well-formed vì renderer parse bằng XML parser; mọi giá trị người dùng đều qua {@link #esc}.</p>
 *
 * <p><b>WHY theo ngôn ngữ:</b> UAT 6.4.1 báo giao diện PDF cần làm lại; bản cũ in nhãn tiếng Anh và tên enum thô
 * ({@code CONFIRMED}, {@code CASH}) cho cả phụ huynh Việt. Nay nhãn theo ngôn ngữ người tải (tham số {@code lang}),
 * mặc định theo ngôn ngữ của đơn vị thu tiền.</p>
 *
 * <p><b>WHY chỉ dùng bảng và màu phẳng:</b> renderer là Flying Saucer (CSS 2.1): không flex, không grid, không
 * gradient. Bảng cho bố cục ổn định giữa các phiên bản renderer.</p>
 */
@Service
@RequiredArgsConstructor
public class InvoicePdfService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PdfRenderSupport pdf;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;
    private final TenantLanguageService tenantLanguages;

    /** Thông tin bên bán in ở đầu chứng từ. */
    record Seller(String name, String taxCode, String address, String phone) {}

    public byte[] render(Invoice invoice) {
        return render(invoice, null);
    }

    /** @param lang ngôn ngữ chứng từ; null/rỗng → ngôn ngữ của đơn vị thu tiền. */
    public byte[] render(Invoice invoice, String lang) {
        Partner partner = invoice.getPartnerId() == null ? null : partnerRepository.findById(invoice.getPartnerId()).orElse(null);
        Seller seller = new Seller(partner == null ? null : partner.getName(), partner == null ? null : partner.getTaxCode(),
                partner == null ? null : partner.getAddress(), partner == null ? null : partner.getPhone());
        String studentName = null;
        if (invoice.getRegistrationRequest() != null && invoice.getRegistrationRequest().getStudentId() != null) {
            studentName = studentRepository.findById(invoice.getRegistrationRequest().getStudentId())
                    .map(s -> s.getFullName()).orElse(null);
        }
        String effective = lang != null && !lang.isBlank() ? lang
                : invoice.getPartnerId() == null ? "en" : tenantLanguages.uiLangFor(invoice.getPartnerId());
        return pdf.toPdf(html(invoice, seller, studentName, effective), "invoice", invoice.getId());
    }

    static String html(Invoice i, Seller seller, String studentName, String lang) {
        Map<String, String> l = InvoicePdfLabels.of(lang);
        LocalDateTime when = i.getConfirmedAt() != null ? i.getConfirmedAt() : i.getCreatedAt();
        String status = i.getStatus() == null ? null : l.getOrDefault("s" + i.getStatus().name(), i.getStatus().name());
        String color = i.getStatus() == null ? "#6b7280" : switch (i.getStatus()) {
            case CONFIRMED -> "#15803d";
            case CANCELLED, REJECTED -> "#b91c1c";
            default -> "#b45309";
        };

        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>")
          .append("@page{size:A4;margin:16mm 14mm}")
          .append("body{font-family:'DejaVu Sans',sans-serif;font-size:10.5pt;color:#111827}")
          .append("table{width:100%;border-collapse:collapse}")
          .append(".head{background:#0f172a;color:#ffffff;padding:5mm 7mm}")
          .append(".seller{font-size:15pt;font-weight:bold}.sub{font-size:8.5pt;color:#cbd5e1;margin-top:1mm}")
          .append(".title{font-size:13pt;font-weight:bold;margin:5mm 0 1mm}")
          .append(".meta{font-size:9pt;color:#4b5563}")
          .append(".chip{display:inline-block;padding:1mm 3mm;border:1px solid ").append(color).append(";color:").append(color)
          .append(";font-weight:bold;font-size:9pt}")
          .append(".kv td{padding:1.6mm 3mm;border-bottom:1px solid #e5e7eb;vertical-align:top}")
          .append(".kv td.k{width:34%;color:#4b5563}")
          .append(".total{background:#f1f5f9;margin-top:4mm}.total td{padding:3mm 5mm}")
          .append(".total .lbl{font-size:10.5pt;font-weight:bold}.total .amt{font-size:18pt;font-weight:bold;text-align:right}")
          .append(".sec{font-size:10pt;font-weight:bold;margin:5mm 0 1mm;color:#0f172a}")
          .append(".notice{margin-top:6mm;font-size:8.5pt;color:#6b7280;border-top:1px solid #e5e7eb;padding-top:3mm}")
          .append("</style></head><body>");

        sb.append("<div class=\"head\"><div class=\"seller\">").append(esc(blankTo(seller.name(), "MoovPark"))).append("</div>");
        String sub = joinNonBlank(" · ", labelled(l.get("taxCode"), seller.taxCode()), seller.address(), labelled(l.get("tel"), seller.phone()));
        if (!sub.isEmpty()) sb.append("<div class=\"sub\">").append(esc(sub)).append("</div>");
        sb.append("</div>");

        sb.append("<div class=\"title\">").append(esc(l.get("receipt"))).append("</div>");
        sb.append("<table><tr><td class=\"meta\">").append(esc(l.get("number"))).append(" #").append(i.getId())
          .append(when == null ? "" : " · " + esc(l.get("issuedOn")) + " " + WHEN.format(when)).append("</td>")
          .append("<td style=\"text-align:right\">");
        if (status != null) sb.append("<span class=\"chip\">").append(esc(status)).append("</span>");
        sb.append("</td></tr></table>");

        sb.append("<table class=\"kv\" style=\"margin-top:4mm\">");
        row(sb, l.get("student"), studentName);
        row(sb, l.get("method"), i.getPaymentMethod() == null ? null
                : l.getOrDefault("m" + i.getPaymentMethod().name(), i.getPaymentMethod().name()));
        row(sb, l.get("reference"), i.getPaymentReference());
        row(sb, l.get("note"), i.getNote());
        sb.append("</table>");

        if (i.getAmount() != null) {
            sb.append("<table class=\"total\"><tr><td class=\"lbl\">").append(esc(l.get("total")))
              .append("</td><td class=\"amt\">").append(esc(money(i.getAmount(), i.getCurrencyCode(), lang))).append("</td></tr></table>");
        }

        boolean hasBuyer = Boolean.TRUE.equals(i.getInvoiceRequested()) || notBlank(i.getCompanyName()) || notBlank(i.getTaxCode());
        if (hasBuyer) {
            sb.append("<div class=\"sec\">").append(esc(l.get("buyer"))).append("</div><table class=\"kv\">");
            row(sb, l.get("company"), i.getCompanyName());
            row(sb, l.get("taxCode"), i.getTaxCode());
            row(sb, l.get("address"), i.getInvoiceAddress());
            row(sb, l.get("email"), i.getInvoiceEmail());
            row(sb, l.get("einvoiceStatus"), i.getEinvoiceStatus() == null ? null
                    : l.getOrDefault("e" + i.getEinvoiceStatus(), i.getEinvoiceStatus()));
            row(sb, l.get("einvoiceNumber"), i.getEinvoiceNumber());
            sb.append("</table>");
        }

        sb.append("<div class=\"notice\">").append(esc(l.get("notice"))).append("</div></body></html>");
        return sb.toString();
    }

    /** Dòng nhãn/giá trị; bỏ dòng khi không có giá trị để chứng từ không đầy ô trống. */
    private static void row(StringBuilder sb, String label, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<tr><td class=\"k\">").append(esc(label)).append("</td><td>").append(esc(value)).append("</td></tr>");
    }

    /** Tiền theo định dạng của ngôn ngữ chứng từ; mã tiền tệ lạ thì in số thường kèm mã. */
    static String money(BigDecimal amount, String currency, String lang) {
        String code = lang == null || lang.isBlank() ? "en" : lang;
        try {
            if (currency != null && !currency.isBlank()) {
                NumberFormat f = NumberFormat.getCurrencyInstance(Locale.forLanguageTag(code));
                f.setCurrency(Currency.getInstance(currency.trim().toUpperCase()));
                // Số nguyên không in ",00" (đồng, yên...): biên lai tiền tròn đọc gọn hơn và không gợi ý có xu lẻ.
                if (amount.stripTrailingZeros().scale() <= 0) f.setMaximumFractionDigits(0);
                return f.format(amount);
            }
        } catch (IllegalArgumentException ignored) {
            // mã tiền tệ không hợp lệ → rơi xuống nhánh số thường
        }
        return amount.stripTrailingZeros().toPlainString() + (currency == null || currency.isBlank() ? "" : " " + currency);
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private static String blankTo(String s, String fallback) { return notBlank(s) ? s : fallback; }

    private static String labelled(String label, String value) { return notBlank(value) ? label + ": " + value : null; }

    private static String joinNonBlank(String sep, String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!notBlank(p)) continue;
            if (sb.length() > 0) sb.append(sep);
            sb.append(p);
        }
        return sb.toString();
    }
}
