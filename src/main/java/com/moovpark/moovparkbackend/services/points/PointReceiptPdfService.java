package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

@Service
@RequiredArgsConstructor
public class PointReceiptPdfService {
    private final PdfRenderSupport pdf;

    public byte[] render(PointReceiptService.ReceiptView receipt) {
        StringBuilder rows = new StringBuilder();
        for (var line : receipt.lines()) {
            // Tuỳ chọn + ghi chú in nhỏ ngay dưới tên món để khách đối chiếu với ly / phần đã nhận.
            StringBuilder detail = new StringBuilder();
            for (String option : line.options()) detail.append("<br/><small>").append(esc(option)).append("</small>");
            if (line.note() != null) detail.append("<br/><small>* ").append(esc(line.note())).append("</small>");
            rows.append("<tr><td>").append(esc(line.name())).append(detail).append("</td><td>")
                    .append(line.quantity()).append("</td><td>").append(line.totalPoints()).append("</td></tr>");
        }
        String html = """
                <html><head><style>@page{size:80mm auto;margin:5mm}body{font-family:'DejaVu Sans';font-size:10pt;color:#111}
                h1{text-align:center;font-size:14pt}.meta{margin:2mm 0}table{width:100%%;border-collapse:collapse}td{padding:1.5mm 0;border-bottom:1px dashed #bbb}td:nth-child(n+2){text-align:right}.copy{text-align:center;font-weight:bold}</style></head>
                <body>%s<h1>%s</h1><div class='meta'>%s</div><div class='meta'>%s</div><div class='meta'>%s</div>
                <table>%s</table><p><b>Total: %d %s</b></p><p>Balance: %s</p><p>%s</p></body></html>
                """.formatted(receipt.copy() ? "<div class='copy'>COPY</div>" : "", esc(receipt.seller().legalName()),
                esc(receipt.receiptNo()), esc(String.valueOf(receipt.issuedAt())), esc(receipt.customer()), rows,
                receipt.totalPoints(), esc(receipt.unitName()), receipt.balanceAfter() == null ? "-" : receipt.balanceAfter(),
                esc(receipt.seller().receiptFooter()));
        return pdf.toPdf(html, "point receipt", null);
    }
}
