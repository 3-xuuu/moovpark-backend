package com.moovpark.moovparkbackend.services.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentDocumentAcceptanceRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * Sinh "Chứng nhận chữ ký hợp đồng" — investor ký điện tử + MoovPark countersign.
 *
 * <p>KHÔNG merge với file PDF hợp đồng gốc: file gốc (Master_Licensing_Agreement.pdf)
 * nằm trong {@code public/documents} của FE (Vercel), backend không đọc được filesystem
 * của FE. Trang chứng nhận này là bằng chứng chữ ký độc lập — investor vẫn tải được văn
 * bản hợp đồng gốc qua {@code /portal/documents}. Xem PORTAL_SALES_TERRITORY_PLAN.md mục D.</p>
 */
@Service
@RequiredArgsConstructor
public class ContractPdfService {

    private final PdfRenderSupport pdfRenderSupport;
    private final UserRepository userRepository;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    public byte[] renderSignatureCertificate(Investment investor, InvestmentDocumentAcceptance contractDoc) {
        String html = buildHtml(investor, contractDoc);
        return pdfRenderSupport.toPdf(html, "contract-signature-certificate", investor.getId());
    }

    private String buildHtml(Investment inv, InvestmentDocumentAcceptance doc) {
        boolean isFranchise = "MOOVOS_FRANCHISE".equals(inv.getProductLine());
        String trackLabel = isFranchise ? "MoovOS Franchise Ecosystem" : "MoovPark Center Licensing";

        String investorSignedBlock = doc != null && doc.getSignatureImage() != null
                ? """
                  <p><b>Ký lúc:</b> %s</p>
                  <p><b>IP:</b> %s &#160; <b>Trình duyệt:</b> %s</p>
                  <img src="%s" style="height:80px;border-bottom:1px solid #333;"/>
                  """.formatted(
                        doc.getAcceptedAt() != null ? doc.getAcceptedAt().format(FMT) : "—",
                        esc(doc.getIpAddress()), esc(doc.getUserAgent()), doc.getSignatureImage())
                : "<p style=\"color:#991b1b\">Chưa ký điện tử.</p>";

        String moovParkBlock;
        if (inv.getCountersignedAt() != null) {
            String adminName = inv.getCountersignedBy() != null
                    ? userRepository.findById(Math.toIntExact(inv.getCountersignedBy()))
                        .map(User::getFullName).orElse("MoovPark")
                    : "MoovPark";
            String sealSrc = pdfRenderSupport.resolveImageSrc(inv.getCountersignSealUrl());
            moovParkBlock = """
                    <p><b>Đại diện MoovPark:</b> %s</p>
                    <p><b>Ký/đóng dấu lúc:</b> %s</p>
                    %s
                    """.formatted(
                            esc(adminName),
                            inv.getCountersignedAt().format(FMT),
                            sealSrc != null ? "<img src=\"" + sealSrc + "\" style=\"height:80px;\"/>" : "");
        } else {
            moovParkBlock = "<p style=\"color:#92400e\">Đang chờ MoovPark ký/đóng dấu.</p>";
        }

        return """
                <html>
                <head><style>
                  body { font-family: 'DejaVu Sans'; font-size: 12px; color: #111; }
                  h1 { font-size: 16px; }
                  .box { border: 1px solid #ddd; border-radius: 8px; padding: 12px; margin-top: 10px; }
                  .label { color: #888; font-size: 10px; text-transform: uppercase; }
                </style></head>
                <body>
                  <h1>Chứng nhận chữ ký hợp đồng</h1>
                  <p><b>Investment #%d</b> — %s (%s)</p>
                  <p class="label">Nhánh sản phẩm</p>
                  <p>%s</p>

                  <div class="box">
                    <p class="label">Nhà đầu tư</p>
                    %s
                  </div>

                  <div class="box">
                    <p class="label">MoovPark</p>
                    %s
                  </div>

                  <p style="color:#888;font-size:10px;margin-top:16px">
                    Chứng nhận này xác nhận đã ký hợp đồng bản pháp lý gốc (tải tại mục
                    "Tài liệu pháp lý" trong Portal). Không thay thế văn bản hợp đồng.
                  </p>
                </body>
                </html>
                """.formatted(
                        inv.getId(), esc(inv.getFullName()), esc(inv.getEmail()),
                        esc(trackLabel), investorSignedBlock, moovParkBlock);
    }
}
