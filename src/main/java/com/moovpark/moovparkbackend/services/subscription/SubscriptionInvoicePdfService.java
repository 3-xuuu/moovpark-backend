package com.moovpark.moovparkbackend.services.subscription;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * PDF receipt for a subscription invoice, including the proration credit as a negative line.
 * HTML must be well-formed XHTML (renderer uses an XML parser); all values go through {@link #esc}.
 */
@Service
@RequiredArgsConstructor
public class SubscriptionInvoicePdfService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PdfRenderSupport pdf;

    public byte[] render(InvoiceSubscription invoice, String partnerName) {
        return pdf.toPdf(html(invoice, partnerName), "subscription invoice", invoice.getId());
    }

    static String html(InvoiceSubscription i, String partnerName) {
        String cur = i.getCurrency() == null ? "" : " " + i.getCurrency();
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>")
          .append("body{font-family:'DejaVu Sans',sans-serif;font-size:12px;color:#111}")
          .append("h1{font-size:20px;margin:0 0 4px}table{width:100%;border-collapse:collapse;margin-top:16px}")
          .append("td{padding:6px 8px;border-bottom:1px solid #ddd}td.k{width:35%;color:#555}")
          .append("</style></head><body>");
        sb.append("<h1>").append(esc(partnerName == null ? "MoovPark" : partnerName)).append("</h1>");
        sb.append("<div>Subscription invoice ").append(esc(i.getOrderId())).append("</div><table>");
        row(sb, "Plan", i.getPlanName());
        row(sb, "Billing period", i.getBillingPeriod() == null ? null : i.getBillingPeriod().name());
        row(sb, "Status", i.getPaymentStatus());
        row(sb, "Paid at", i.getPaymentDate() == null ? null : WHEN.format(i.getPaymentDate()));
        if (i.getProrationCredit() != null && i.getProrationCredit() != 0) {
            // Stored as a negative number: shown as a deduction line.
            row(sb, "Unused-time credit from previous plan", i.getProrationCredit() + cur);
        }
        if (i.getPromoDiscountAmount() != null && i.getPromoDiscountAmount() > 0) {
            row(sb, "Promo " + (i.getPromoCode() == null ? "" : i.getPromoCode()), "-" + i.getPromoDiscountAmount() + cur);
        }
        row(sb, "Total", i.getTotalAmount() == null ? null
                : i.getTotalAmount().stripTrailingZeros().toPlainString() + cur);
        row(sb, "Company", i.getCompanyName());
        row(sb, "Tax code", i.getTaxCode());
        sb.append("</table></body></html>");
        return sb.toString();
    }

    private static void row(StringBuilder sb, String label, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<tr><td class=\"k\">").append(esc(label)).append("</td><td>").append(esc(value)).append("</td></tr>");
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
