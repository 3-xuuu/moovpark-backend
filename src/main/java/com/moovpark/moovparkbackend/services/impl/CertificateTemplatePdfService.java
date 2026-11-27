package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateTemplateDetail;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Render mẫu chứng chỉ -> PDF (landscape diploma).
 *
 * <p>Font Unicode + resolve ảnh nằm ở {@link PdfRenderSupport}: font DejaVu để tên
 * tiếng Việt không vỡ thành "#", {@code resolveImageSrc} đổi path tương đối thành
 * {@code file:} URI tuyệt đối (renderer không có base URI → ảnh trắng).</p>
 *
 * <p><b>XHTML strict:</b> OpenHTMLtoPDF parse bằng XML parser → self-close thẻ
 * rỗng (img/br), escape text qua {@link #esc}. Không hỗ trợ flexbox → dùng
 * table cho layout chữ ký 2 cột.</p>
 */
@Service
@RequiredArgsConstructor
public class CertificateTemplatePdfService {

    private final PdfRenderSupport pdf;
    private final com.moovpark.moovparkbackend.services.QRCodeService qrCodeService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMMM yyyy");

    /** Preview mẫu trống với dữ liệu mẫu (builder bấm "Xem PDF"). */
    public byte[] renderPreview(CertificateTemplateDetail t) {
        return pdf.toPdf(buildHtml(t, "Student Name", "Sample Class", "Sample Course", LocalDate.now()),
                "certificate preview", t.id());
    }

    /** Render chứng chỉ đã cấp cho 1 học sinh (dữ liệu thật). */
    public byte[] renderCertificate(CertificateTemplateDetail t, String studentName,
                                    String className, String courseName, LocalDate awardDate) {
        return renderCertificate(t, studentName, className, courseName, awardDate, null, null);
    }

    /**
     * Chứng chỉ có mã tra cứu: {@code verifyUrl} được mã hoá thành QR ở góc dưới, kèm mã chữ để nhập tay. Cả hai null → như
     * chứng chỉ không có mã (Academy, mẫu xem thử).
     */
    public byte[] renderCertificate(CertificateTemplateDetail t, String studentName,
                                    String className, String courseName, LocalDate awardDate,
                                    String verifyUrl, String verificationCode) {
        String html = buildHtml(t, blankToDefault(studentName, "—"), className, courseName,
                awardDate != null ? awardDate : LocalDate.now());
        if (verifyUrl != null && verificationCode != null) {
            String qr = "<table class=\"verify\"><tr><td><img class=\"qr\" src=\"data:image/png;base64,"
                    + qrCodeService.generateQrCode(verifyUrl) + "\" /></td><td class=\"verify-code\">"
                    + esc(verificationCode) + "</td></tr></table>";
            html = html.replace("</div></body></html>", qr + "</div></body></html>");
        }
        return pdf.toPdf(html, "certificate", t.id());
    }

    // ──────────────────────── HTML builder ────────────────────────

    private String buildHtml(CertificateTemplateDetail t, String studentName,
                             String className, String courseName, LocalDate awardDate) {
        String primary = blankToDefault(t.primaryColor(), "#1d3a8a");
        String accent = blankToDefault(t.accentColor(), "#c9a227");
        String dateStr = awardDate.format(DATE_FMT);

        StringBuilder sb = new StringBuilder(4096);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/>");
        sb.append("<style>").append(styleCss(primary, accent, t.orientation(), t.pageSize(), t.borderStyle()))
          .append("</style></head><body>");

        // Ảnh nền full-bleed (absolute) — nội dung nằm trên (frame position:relative).
        String bg = pdf.resolveImageSrc(t.backgroundImageUrl());
        if (bg != null) {
            sb.append("<img class=\"bg\" src=\"").append(esc(bg)).append("\" />");
        }

        sb.append("<div class=\"frame\">");

        // Logo trung tâm (đầu chứng chỉ).
        String logo = pdf.resolveImageSrc(t.logoUrl());
        if (logo != null) {
            sb.append("<img class=\"logo\" src=\"").append(esc(logo)).append("\" />");
        }

        sb.append("<div class=\"heading\">")
          .append(esc(blankToDefault(t.headingText(), "CERTIFICATE OF ACHIEVEMENT"))).append("</div>");
        sb.append("<div class=\"accent-rule\"></div>");

        sb.append("<div class=\"subheading\">")
          .append(esc(blankToDefault(t.subheadingText(), "This certificate is proudly presented to")))
          .append("</div>");

        // Tên người nhận — điểm nhấn lớn nhất.
        sb.append("<div class=\"recipient\">").append(esc(studentName)).append("</div>");
        sb.append("<div class=\"recipient-line\"></div>");

        // Thân (placeholder thay bằng dữ liệu thật). Mặc định nếu trống.
        String body = notBlank(t.bodyText())
                ? t.bodyText()
                : "has successfully completed {courseName} in class {className}.";
        sb.append("<div class=\"body\">")
          .append(esc(substitute(body, studentName, className, courseName, dateStr)))
          .append("</div>");

        sb.append("<div class=\"date\">").append(esc(dateStr)).append("</div>");

        // Con dấu (giữa khối chữ ký).
        String seal = pdf.resolveImageSrc(t.sealImageUrl());

        // Chữ ký 2 cột (table — không flex).
        appendSignatures(sb, t, seal, accent);

        if (notBlank(t.footerText())) {
            sb.append("<div class=\"footer\">").append(esc(t.footerText())).append("</div>");
        }

        sb.append("</div></body></html>");
        return sb.toString();
    }

    /**
     * Hàng chữ ký: trái = sig1, giữa = con dấu (nếu có), phải = sig2. Mỗi ô chữ
     * ký: ảnh ký (tuỳ chọn) trên 1 đường kẻ, dưới là tên + chức danh.
     */
    private void appendSignatures(StringBuilder sb, CertificateTemplateDetail t, String seal, String accent) {
        boolean hasSig1 = notBlank(t.signature1Name()) || notBlank(t.signature1ImageUrl());
        boolean hasSig2 = notBlank(t.signature2Name()) || notBlank(t.signature2ImageUrl());
        if (!hasSig1 && !hasSig2 && seal == null) return;

        sb.append("<table class=\"sigs\"><tr>");
        sb.append("<td class=\"sig\">");
        if (hasSig1) appendSignatureCell(sb, t.signature1Name(), t.signature1Title(), t.signature1ImageUrl());
        sb.append("</td>");
        sb.append("<td class=\"seal-cell\">");
        if (seal != null) sb.append("<img class=\"seal\" src=\"").append(esc(seal)).append("\" />");
        sb.append("</td>");
        sb.append("<td class=\"sig\">");
        if (hasSig2) appendSignatureCell(sb, t.signature2Name(), t.signature2Title(), t.signature2ImageUrl());
        sb.append("</td>");
        sb.append("</tr></table>");
    }

    private void appendSignatureCell(StringBuilder sb, String name, String title, String imageUrl) {
        String sigImg = pdf.resolveImageSrc(imageUrl);
        if (sigImg != null) {
            sb.append("<img class=\"sig-img\" src=\"").append(esc(sigImg)).append("\" />");
        }
        sb.append("<div class=\"sig-line\"></div>");
        sb.append("<div class=\"sig-name\">").append(esc(blankToDefault(name, ""))).append("</div>");
        if (notBlank(title)) {
            sb.append("<div class=\"sig-title\">").append(esc(title)).append("</div>");
        }
    }

    /** Thay placeholder trong body text. esc() chạy SAU khi đã thay. */
    private String substitute(String tpl, String studentName, String className, String courseName, String date) {
        return tpl.replace("{studentName}", blankToDefault(studentName, ""))
                  .replace("{className}", blankToDefault(className, ""))
                  .replace("{courseName}", blankToDefault(courseName, ""))
                  .replace("{date}", blankToDefault(date, ""));
    }

    // ──────────────────────── CSS ────────────────────────

    private String styleCss(String primary, String accent, String orientation, String pageSize, String borderStyle) {
        String size = "LETTER".equalsIgnoreCase(pageSize) ? "letter" : "A4";
        String orient = "PORTRAIT".equalsIgnoreCase(orientation) ? "portrait" : "landscape";
        return "@page{size:" + size + " " + orient + ";margin:0;}"
                + "body{font-family:'DejaVu Sans',Arial,sans-serif;color:#1f2937;margin:0;padding:0;}"
                // WHY z-index tường minh: OpenHTMLtoPDF vẽ phần tử absolute KHÔNG z-index
                // ĐÈ LÊN phần tử relative đứng sau (ngược CSS chuẩn) → ảnh nền che hết chữ
                // + con dấu. Ép bg xuống dưới (-1), frame nổi lên trên (1).
                + ".bg{position:absolute;top:0;left:0;width:100%;height:100%;z-index:-1;}"
                + ".frame{position:relative;z-index:1;margin:1cm;padding:1.1cm 1.6cm;text-align:center;"
                + frameBorderCss(primary, accent, borderStyle) + "}"
                + ".logo{max-height:70px;max-width:200px;margin-bottom:6px;}"
                + ".heading{font-size:30px;font-weight:bold;letter-spacing:3px;color:" + primary + ";margin:4px 0;}"
                + ".accent-rule{width:140px;height:3px;background:" + accent + ";margin:6px auto 14px;}"
                + ".subheading{font-size:12px;letter-spacing:2px;color:#6b7280;text-transform:uppercase;}"
                + ".recipient{font-size:40px;font-weight:bold;color:" + accent + ";margin:10px 0 2px;}"
                + ".recipient-line{width:60%;height:1px;background:#d1d5db;margin:0 auto 14px;}"
                // WHY width tường minh thay max-width: block width:auto khiến OpenHTMLtoPDF
                // tính margin:auto = 0 (neo trái). Đặt width cố định → margin:0 auto căn giữa.
                + ".body{font-size:13px;line-height:1.7;color:#4b5563;text-align:center;width:76%;margin:0 auto 10px;}"
                + ".date{font-size:12px;font-weight:bold;color:" + primary + ";margin-bottom:6px;}"
                + ".sigs{width:90%;margin:18px auto 0;border-collapse:collapse;}"
                + ".sigs td{vertical-align:bottom;text-align:center;padding:0 10px;}"
                + ".sig{width:34%;}"
                + ".seal-cell{width:32%;text-align:center;vertical-align:middle;}"
                + ".seal{max-height:130px;max-width:130px;}"
                + ".sig-img{max-height:42px;margin-bottom:2px;}"
                + ".sig-line{border-top:1.5px solid #374151;width:80%;margin:0 auto 4px;}"
                + ".sig-name{font-size:12px;font-weight:bold;color:#111827;}"
                + ".sig-title{font-size:10px;color:#6b7280;}"
                + ".footer{font-size:9.5px;color:#9ca3af;margin-top:14px;}"
                + ".verify{margin:10px 0 0 auto;border-collapse:collapse;}"
                + ".verify td{vertical-align:middle;padding:0 0 0 6px;}"
                + ".qr{width:100px;height:100px;}"
                + ".verify-code{font-size:9px;color:#6b7280;letter-spacing:0.5px;}";
    }

    /** Viền khung theo style: CLASSIC=viền đôi, MODERN=viền nhấn, PLAIN=không. */
    private String frameBorderCss(String primary, String accent, String borderStyle) {
        return switch (borderStyle == null ? "CLASSIC" : borderStyle.toUpperCase()) {
            case "PLAIN" -> "border:none;";
            case "MODERN" -> "border:6px solid " + primary + ";outline:2px solid " + accent
                    + ";outline-offset:-12px;";
            default -> // CLASSIC: viền đôi (ngoài đậm primary, trong mảnh accent).
                    "border:3px solid " + primary + ";box-shadow:inset 0 0 0 6px " + accent
                    + ",inset 0 0 0 7px " + primary + ";";
        };
    }

    // ──────────────────────── helpers ────────────────────────

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String blankToDefault(String s, String def) {
        return notBlank(s) ? s : def;
    }

    private String esc(String s) {
        return PdfRenderSupport.esc(s);
    }
}
