package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * Biên lai / hoá đơn thu tiền dạng PDF (TC-H-03, TC-C-09). Một mẫu chung cho staff (tải hoá đơn) và phụ huynh (biên lai).
 *
 * <p>Đây là chứng từ thu tiền nội bộ, KHÔNG phải hoá đơn điện tử VAT (số hoá đơn điện tử, nếu đã phát hành, chỉ được in
 * lại ở đây). HTML phải well-formed vì renderer parse bằng XML parser; mọi giá trị người dùng đều qua {@link #esc}.</p>
 */
@Service
@RequiredArgsConstructor
public class InvoicePdfService {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PdfRenderSupport pdf;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;

    public byte[] render(Invoice invoice) {
        String partnerName = invoice.getPartnerId() == null ? null
                : partnerRepository.findById(invoice.getPartnerId()).map(Partner::getName).orElse(null);
        String studentName = null;
        if (invoice.getRegistrationRequest() != null && invoice.getRegistrationRequest().getStudentId() != null) {
            studentName = studentRepository.findById(invoice.getRegistrationRequest().getStudentId())
                    .map(s -> s.getFullName()).orElse(null);
        }
        return pdf.toPdf(html(invoice, partnerName, studentName), "invoice", invoice.getId());
    }

    static String html(Invoice i, String partnerName, String studentName) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset=\"UTF-8\"/><style>")
          .append("body{font-family:'DejaVu Sans',sans-serif;font-size:12px;color:#111}")
          .append("h1{font-size:20px;margin:0 0 4px}table{width:100%;border-collapse:collapse;margin-top:16px}")
          .append("td{padding:6px 8px;border-bottom:1px solid #ddd}td.k{width:35%;color:#555}")
          .append("</style></head><body>");
        sb.append("<h1>").append(esc(partnerName == null ? "MoovPark" : partnerName)).append("</h1>");
        sb.append("<div>").append(Boolean.TRUE.equals(i.getInvoiceRequested()) ? "VAT invoice" : "Payment receipt")
          .append(" #").append(i.getId()).append("</div><table>");
        row(sb, "Status", i.getStatus() == null ? null : i.getStatus().name());
        row(sb, "Student", studentName);
        row(sb, "Amount", i.getAmount() == null ? null
                : i.getAmount().stripTrailingZeros().toPlainString() + (i.getCurrencyCode() == null ? "" : " " + i.getCurrencyCode()));
        row(sb, "Payment method", i.getPaymentMethod() == null ? null : i.getPaymentMethod().name());
        row(sb, "Reference", i.getPaymentReference());
        row(sb, "Confirmed at", i.getConfirmedAt() == null ? null : WHEN.format(i.getConfirmedAt()));
        row(sb, "Note", i.getNote());
        row(sb, "Company", i.getCompanyName());
        row(sb, "Tax code", i.getTaxCode());
        row(sb, "Invoice address", i.getInvoiceAddress());
        row(sb, "Invoice email", i.getInvoiceEmail());
        row(sb, "E-invoice status", i.getEinvoiceStatus());
        if (i.getEinvoiceNumber() != null) row(sb, "E-invoice number", i.getEinvoiceNumber());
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
