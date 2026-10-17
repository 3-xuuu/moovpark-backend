package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Row;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.moovpark.moovparkbackend.services.PdfRenderSupport.esc;

/**
 * Dựng PDF phiếu kỳ theo layout khối (docs/HOC_BA_DIEN_TU_PLAN.md §3.7f): khổ giấy, chiều chữ (LTR / RTL), màu, danh sách khối, và
 * song ngữ — mỗi nhãn in ngôn ngữ chính, kèm ngôn ngữ phụ xếp chồng hoặc cùng dòng. HTML phải là XHTML chặt (không flexbox): bố cục
 * nhiều cột dùng {@code <table>}. Font Việt / Ả Rập / Hán / Thái do {@link PdfRenderSupport} lo.
 */
@Service
@RequiredArgsConstructor
public class ReportLayoutPdfService {

    /** Ngôn ngữ viết phải sang trái: layout {@code direction = AUTO} tự bật RTL khi ngôn ngữ chính thuộc nhóm này. */
    static final Set<String> RTL_LANGS = Set.of("ar", "he", "fa", "ur");

    private final PdfRenderSupport pdf;
    private final QRCodeService qrCodeService;

    @Value("${app.backend.public-base-url}")
    private String publicBaseUrl;


    public byte[] render(LayoutDocument doc, ReportLayoutData data, String requestedLang) {
        return pdf.toPdf(html(doc, data, requestedLang), "report layout", null);
    }

    /** Ngôn ngữ chính: cấu hình layout trước, rồi ngôn ngữ người xem yêu cầu, cuối cùng tiếng Anh. */
    public static String primaryOf(LayoutDocument doc, String requestedLang) {
        String p = doc.locale().primary();
        if (p != null && !p.isBlank()) return p.toLowerCase(Locale.ROOT);
        return requestedLang == null || requestedLang.isBlank() ? "en" : requestedLang.toLowerCase(Locale.ROOT);
    }

    String html(LayoutDocument doc, ReportLayoutData d, String requestedLang) {
        String primary = primaryOf(doc, requestedLang);
        String secondary = doc.locale().secondary() == null || doc.locale().secondary().isBlank()
                || doc.locale().secondary().equalsIgnoreCase(primary) ? null : doc.locale().secondary().toLowerCase(Locale.ROOT);
        boolean rtl = switch (doc.page().directionOrDefault()) {
            case "RTL" -> true;
            case "LTR" -> false;
            default -> RTL_LANGS.contains(primary);
        };
        Ctx ctx = new Ctx(doc, d, primary, secondary, "INLINE".equals(doc.locale().modeOrDefault()), rtl);

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\" dir=\"").append(rtl ? "rtl" : "ltr").append("\"><head>");
        sb.append("<meta charset=\"UTF-8\"/><style>").append(css(doc, rtl)).append("</style></head><body>");
        for (Block block : doc.blocks()) appendBlock(sb, block, ctx);
        electronicApproval(sb, ctx);
        sb.append("</body></html>");
        return sb.toString();
    }

    // ───────────────────────── khối ─────────────────────────

    private void appendBlock(StringBuilder sb, Block b, Ctx c) {
        switch (b.type()) {
            case "HEADER" -> header(sb, b, c);
            case "STUDENT_INFO" -> studentInfo(sb, b, c);
            case "GRADE_TABLE" -> gradeTable(sb, b, c);
            case "CLASSIFICATION" -> pairs(sb, b, c, c.d.classifications(), "CLASSIFICATION");
            case "CUSTOM_FIELDS" -> pairs(sb, b, c, c.d.customFields(), null);
            case "COMMENT" -> comment(sb, b, c);
            case "AI_HIGHLIGHTS" -> highlights(sb, b, c);
            case "SIGNATURES" -> signatures(sb, b, c);
            case "RADAR" -> radar(sb, b, c);
            case "ATTENDANCE" -> attendance(sb, b, c);
            case "PROGRESS_CHART" -> progress(sb, b, c);
            case "RICH_TEXT" -> richText(sb, b, c);
            case "FOOTER" -> footer(sb, b, c);
            case "PAGE_BREAK" -> sb.append("<div style=\"page-break-after:always;\"></div>");
            default -> { /* loại lạ đã bị chặn khi lưu */ }
        }
    }

    private void header(StringBuilder sb, Block b, Ctx c) {
        sb.append("<table class=\"hdr\"><tr>");
        String logo = pdf.resolveImageSrc(c.doc.theme().logoUrl());
        if (logo != null) sb.append("<td class=\"hdr-logo\"><img class=\"logo\" src=\"").append(esc(logo)).append("\" /></td>");
        sb.append("<td class=\"hdr-title\"><div class=\"banner\">")
                .append(bilingual(b.title(), c.fallback("REPORT"), c)).append("</div>");
        if (c.d.centerName() != null) sb.append("<div class=\"center\">").append(esc(c.d.centerName())).append("</div>");
        sb.append("</td></tr></table>");
        String period = pick(c.d.periodName(), c.primary);
        if (period != null) {
            sb.append("<div class=\"period\">").append(esc(period));
            String second = c.secondary == null ? null : pick(c.d.periodName(), c.secondary);
            if (second != null && !second.equals(period)) sb.append(" / ").append(esc(second));
            sb.append("</div>");
        }
    }

    private void studentInfo(StringBuilder sb, Block b, Ctx c) {
        sb.append("<table class=\"info\">");
        infoRow(sb, c, "STUDENT", c.d.studentName());
        infoRow(sb, c, "CLASS", c.d.className());
        infoRow(sb, c, "PROGRAM", c.d.programName());
        infoRow(sb, c, "TEACHER", c.d.teacherName());
        infoRow(sb, c, "LEVEL", c.d.level());
        // Hạng chỉ có khi quyền riêng tư cho phép và lớp đủ đông (ReportInsightsService); null thì không hiện gì.
        if (c.d.rank() != null && c.d.classSize() != null) infoRow(sb, c, "RANK", c.d.rank() + " / " + c.d.classSize());
        sb.append("</table>");
    }

    private void infoRow(StringBuilder sb, Ctx c, String key, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<tr><th>").append(system(key, c)).append("</th><td>").append(esc(value)).append("</td></tr>");
    }

    private void gradeTable(StringBuilder sb, Block b, Ctx c) {
        sectionTitle(sb, b, c, "GRADES");
        if (c.d.items().isEmpty()) return;
        boolean average = b.columns().contains("classAverage") && c.d.items().stream().anyMatch(r -> r.average() != null);
        sb.append("<table class=\"grid\"><thead><tr><th>").append(system("ITEM", c)).append("</th><th class=\"val\">")
                .append(system("RESULT", c)).append("</th>");
        if (average) sb.append("<th class=\"val\">").append(system("CLASS_AVG", c)).append("</th>");
        sb.append("</tr></thead><tbody>");
        for (Row r : c.d.items()) {
            sb.append("<tr><td style=\"padding-").append(c.rtl ? "right" : "left").append(":").append(6 + r.depth() * 14).append("px;\">")
                    .append(bilingual(r.label(), "", c)).append("</td><td class=\"val\">").append(esc(r.value())).append("</td>");
            if (average) sb.append("<td class=\"val\">").append(r.average() == null ? "" : esc(r.average())).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</tbody></table>");
    }

    /** Radar mạng nhện (ảnh có tên trục) ở giữa, bảng số theo thứ tự trục bên dưới; có kỳ trước / trung bình lớp thì vẽ thêm. */
    private void radar(StringBuilder sb, Block b, Ctx c) {
        List<ReportLayoutData.Axis> axes = c.d.radar();
        if (axes.isEmpty()) return;
        sectionTitle(sb, b, c, "RADAR");
        boolean previous = axes.stream().anyMatch(a -> a.previous() != null);
        boolean average = axes.stream().anyMatch(a -> a.classAverage() != null);
        byte[] png = ChartImages.radarPng(axes.stream().map(ReportLayoutData.Axis::value).toList(),
                previous ? axes.stream().map(ReportLayoutData.Axis::previous).toList() : null,
                average ? axes.stream().map(ReportLayoutData.Axis::classAverage).toList() : null,
                colorOf(c), axes.stream().map(a -> pick(a.label(), c.primary)).toList());
        String color = c.doc.theme().colorOrDefault();
        // KÍCH THƯỚC ẢNH PHẢI LÀ SỐ TUYỆT ĐỐI (px), không dùng %: OpenHTMLtoPDF bỏ hẳn ảnh (PDF vẫn sinh ra, chỉ còn bảng số và
        // một khoảng trắng) khi ô bảng đặt width theo % còn ảnh đặt width:100%. Đã tái hiện — xem ReportLayoutRadarPdfTest.
        if (png != null) sb.append("<div class=\"radar-chart\"><img src=\"").append(ChartImages.dataUri(png))
                .append("\" width=\"").append(ChartImages.WIDTH).append("\" height=\"").append(ChartImages.HEIGHT).append("\" /></div>");
        sb.append("<table class=\"grid radar-grid\"><thead><tr><th>#</th><th>").append(system("ITEM", c)).append("</th>");
        sb.append("<th class=\"val\">").append(swatch(color)).append(system("CURRENT", c)).append("</th>");
        if (previous) sb.append("<th class=\"val\">").append(swatch("#9ca3af"))
                .append(system("PLACEMENT".equals(c.d.radarPreviousKind()) ? "PLACEMENT" : "PREVIOUS", c)).append("</th>");
        if (average) sb.append("<th class=\"val\">").append(swatch("#f59e0b")).append(system("CLASS_AVG", c)).append("</th>");
        sb.append("</tr></thead><tbody>");
        int index = 1;
        for (ReportLayoutData.Axis a : axes) {
            sb.append("<tr><td>").append(index++).append("</td><td>").append(bilingual(a.label(), "", c)).append("</td><td class=\"val\">")
                    .append(percent(a.value())).append("</td>");
            if (previous) sb.append("<td class=\"val\">").append(a.previous() == null ? "" : percent(a.previous())).append("</td>");
            if (average) sb.append("<td class=\"val\">").append(a.classAverage() == null ? "" : percent(a.classAverage())).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</tbody></table>");
    }

    /** Thanh xếp chồng có mặt / vắng / có phép và số buổi từng loại. */
    private void attendance(StringBuilder sb, Block b, Ctx c) {
        ReportLayoutData.Attendance a = c.d.attendance();
        if (a == null || a.total() == 0) return;
        sectionTitle(sb, b, c, "ATTENDANCE");
        sb.append("<table class=\"stack\"><tr>");
        stackCell(sb, a.present(), a.total(), "#16a34a");
        stackCell(sb, a.excused(), a.total(), "#f59e0b");
        stackCell(sb, a.absent(), a.total(), "#dc2626");
        sb.append("</tr></table><table class=\"legend\"><tr>");
        legendCell(sb, "#16a34a", system("PRESENT", c) + ": " + a.present());
        legendCell(sb, "#f59e0b", system("EXCUSED", c) + ": " + a.excused());
        legendCell(sb, "#dc2626", system("ABSENT", c) + ": " + a.absent());
        sb.append("</tr></table>");
    }

    /** Điểm chung của học viên qua các kỳ (cần từ hai kỳ trở lên mới gọi là tiến bộ). */
    private void progress(StringBuilder sb, Block b, Ctx c) {
        List<ReportLayoutData.ProgressPoint> points = c.d.progress();
        if (points.size() < 2) return;
        sectionTitle(sb, b, c, "PROGRESS");
        sb.append("<table class=\"bars\">");
        for (ReportLayoutData.ProgressPoint p : points) {
            int width = (int) Math.round(Math.max(0, Math.min(1, p.value())) * 100);
            sb.append("<tr><td class=\"bar-label\">").append(bilingual(p.period(), "", c)).append("</td><td class=\"bar-cell\"><div class=\"bar\" style=\"width:")
                    .append(width).append("%;\"></div></td><td class=\"bar-val\">").append(percent(p.value())).append("</td></tr>");
        }
        sb.append("</table>");
    }

    private static void stackCell(StringBuilder sb, int part, int total, String color) {
        if (part <= 0) return;
        sb.append("<td style=\"width:").append(Math.max(1, Math.round(part * 100.0 / total))).append("%;background:").append(color)
                .append(";height:14px;\">&#160;</td>");
    }

    private static void legendCell(StringBuilder sb, String color, String text) {
        sb.append("<td class=\"sw\" style=\"background:").append(color).append(";\">&#160;</td><td class=\"legend-text\">")
                .append(text).append("</td>");
    }

    private static String swatch(String color) {
        return "<span style=\"color:" + color + ";\">&#9632;</span> ";
    }

    private static String percent(double value) {
        return Math.round(Math.max(0, Math.min(1, value)) * 100) + "%";
    }

    private static java.awt.Color colorOf(Ctx c) {
        try {
            return java.awt.Color.decode(c.doc.theme().colorOrDefault());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void pairs(StringBuilder sb, Block b, Ctx c, List<Row> rows, String defaultTitleKey) {
        if (rows.isEmpty()) return;
        sectionTitle(sb, b, c, defaultTitleKey);
        sb.append("<table class=\"grid\"><tbody>");
        for (Row r : rows) {
            sb.append("<tr><th>").append(bilingual(r.label(), "", c)).append("</th><td>").append(esc(r.value())).append("</td></tr>");
        }
        sb.append("</tbody></table>");
    }

    private void comment(StringBuilder sb, Block b, Ctx c) {
        sectionTitle(sb, b, c, "COMMENT");
        sb.append("<div class=\"box\">").append(esc(c.d.comment() == null ? "" : c.d.comment()).replace("\n", "<br/>")).append("</div>");
    }

    private void highlights(StringBuilder sb, Block b, Ctx c) {
        bullets(sb, c, "STRENGTHS", c.d.strengths());
        bullets(sb, c, "IMPROVEMENTS", c.d.improvements());
        bullets(sb, c, "NEXT_STEPS", c.d.nextSteps());
    }

    private void bullets(StringBuilder sb, Ctx c, String key, List<String> items) {
        if (items == null || items.isEmpty()) return;
        sb.append("<div class=\"sec\">").append(system(key, c)).append("</div><ul>");
        for (String item : items) sb.append("<li>").append(esc(item)).append("</li>");
        sb.append("</ul>");
    }

    private void signatures(StringBuilder sb, Block b, Ctx c) {
        if (b.signers().isEmpty()) return;
        sb.append("<table class=\"sigs\"><tr>");
        for (LayoutDocument.Signer s : b.signers()) {
            String image = s.imageUrl() == null ? null : pdf.resolveImageSrc(s.imageUrl());
            sb.append("<td class=\"sig\"><div class=\"sig-space\">");
            if (image != null) sb.append("<img class=\"sig-img\" src=\"").append(esc(image)).append("\" />");
            sb.append("</div><div class=\"sig-line\"></div><div class=\"sig-title\">")
                    .append(bilingual(s.title(), "", c)).append("</div>");
            if (s.name() != null && !s.name().isBlank()) sb.append("<div class=\"sig-name\">").append(esc(s.name())).append("</div>");
            sb.append("</td>");
        }
        sb.append("</tr></table>");
    }

    /** Audit block generated by the server. Layout editors cannot alter signer identity or fingerprint. */
    private void electronicApproval(StringBuilder sb, Ctx c) {
        if (c.d.signatures().isEmpty() && c.d.contentHash() == null && c.d.verificationCode() == null) return;
        sb.append("<div class=\"e-sign\"><div class=\"e-sign-title\">")
                .append(esc(audit(c.primary, "title"))).append("</div>");
        if (!c.d.signatures().isEmpty()) {
            sb.append("<table class=\"e-signers\">");
            for (ReportSignature s : c.d.signatures()) {
                sb.append("<tr><td class=\"e-check\">&#10003;</td><td><b>").append(esc(s.name())).append("</b><br/><span>")
                        .append(esc(role(c.primary, s.role()))).append(" · ")
                        .append(esc(action(c.primary, s.action(), s.approvalStep()))).append(" · ")
                        .append(esc(s.signedAt() == null ? "" : s.signedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                        .append("</span></td></tr>");
            }
            sb.append("</table>");
        }
        sb.append("<table class=\"e-proof\"><tr><td>");
        if (c.d.revisionNo() != null) sb.append("<b>").append(esc(audit(c.primary, "revision"))).append(":</b> ")
                .append(c.d.revisionNo()).append("<br/>");
        if (c.d.contentHash() != null) sb.append("<b>SHA-256:</b> <span class=\"hash\">")
                .append(esc(c.d.contentHash())).append("</span><br/>");
        if (c.d.verificationCode() != null) sb.append("<b>").append(esc(audit(c.primary, "code"))).append(":</b> ")
                .append(esc(c.d.verificationCode()));
        sb.append("</td>");
        if (c.d.verificationCode() != null) {
            String base = publicBaseUrl == null ? "" : publicBaseUrl.replaceAll("/+$", "");
            String url = base + "/api/public/report-cards/verify/" + c.d.verificationCode() + "/view";
            sb.append("<td class=\"e-qr\"><img src=\"data:image/png;base64,")
                    .append(qrCodeService.generateQrCode(url)).append("\"/><br/>")
                    .append(esc(audit(c.primary, "scan"))).append("</td>");
        }
        sb.append("</tr></table></div>");
    }

    private static String audit(String lang, String key) {
        boolean vi = "vi".equals(lang);
        return switch (key) {
            case "title" -> vi ? "Xác nhận điện tử bằng tài khoản đã đăng nhập" : "Electronic approval by authenticated accounts";
            case "revision" -> vi ? "Phiên bản" : "Revision";
            case "code" -> vi ? "Mã xác minh" : "Verification code";
            case "scan" -> vi ? "Quét để xác minh" : "Scan to verify";
            default -> key;
        };
    }

    private static String role(String lang, String role) {
        boolean vi = "vi".equals(lang);
        return switch (role == null ? "" : role) {
            case "TEACHER" -> vi ? "Giáo viên" : "Teacher";
            case "OWNER" -> vi ? "Chủ trung tâm" : "Center owner";
            case "ACADEMIC" -> vi ? "Học vụ" : "Academic staff";
            default -> vi ? "Nhân sự" : "Staff";
        };
    }

    private static String action(String lang, String action, int step) {
        boolean vi = "vi".equals(lang);
        if ("SUBMIT".equals(action)) return vi ? "Đã nộp và ký" : "Submitted and signed";
        return vi ? "Đã duyệt và ký" + (step > 0 ? " · bước " + step : "")
                : "Approved and signed" + (step > 0 ? " · step " + step : "");
    }

    private void richText(StringBuilder sb, Block b, Ctx c) {
        String text = substitute(textOf(b.text(), c.primary), c);
        if (text == null || text.isBlank()) return;
        sb.append("<div class=\"rich\">").append(esc(text).replace("\n", "<br/>"));
        if (c.secondary != null && b.text() != null && b.text().get(c.secondary) != null) {
            sb.append("<div class=\"sub\">").append(esc(substitute(b.text().get(c.secondary), c)).replace("\n", "<br/>")).append("</div>");
        }
        sb.append("</div>");
    }

    private void footer(StringBuilder sb, Block b, Ctx c) {
        String text = substitute(textOf(b.text(), c.primary), c);
        if (text == null || text.isBlank()) return;
        sb.append("<div class=\"footer\">").append(esc(text)).append("</div>");
    }

    private void sectionTitle(StringBuilder sb, Block b, Ctx c, String defaultKey) {
        String custom = bilingualOrNull(b.title(), c);
        if (custom == null && defaultKey == null) return;
        sb.append("<div class=\"sec\">").append(custom != null ? custom : system(defaultKey, c)).append("</div>");
    }

    // ───────────────────────── nhãn song ngữ ─────────────────────────

    /** Nhãn ngôn ngữ chính, kèm ngôn ngữ phụ khi có: INLINE "A / B", STACKED hai dòng (dòng phụ nhỏ, xám). */
    private String bilingual(Map<String, String> labels, String fallback, Ctx c) {
        String s = bilingualOrNull(labels, c);
        return s != null ? s : esc(fallback);
    }

    private String bilingualOrNull(Map<String, String> labels, Ctx c) {
        String primary = pick(labels, c.primary);
        if (primary == null) return null;
        String second = c.secondary == null ? null : labels.get(c.secondary);
        if (second == null || second.equals(primary)) return esc(primary);
        return c.inline ? esc(primary) + " / " + esc(second)
                : esc(primary) + "<div class=\"sub\">" + esc(second) + "</div>";
    }

    private String system(String key, Ctx c) {
        String primary = lookup(c.primary, key);
        String second = c.secondary == null ? null : lookupOrNull(c.secondary, key);
        if (second == null || second.equals(primary)) return esc(primary);
        return c.inline ? esc(primary) + " / " + esc(second)
                : esc(primary) + "<div class=\"sub\">" + esc(second) + "</div>";
    }

    private static String pick(Map<String, String> labels, String lang) {
        if (labels == null || labels.isEmpty()) return null;
        if (lang != null && labels.get(lang) != null) return labels.get(lang);
        if (labels.get("en") != null) return labels.get("en");
        return labels.values().iterator().next();
    }

    private static String textOf(Map<String, String> text, String lang) {
        return pick(text, lang);
    }

    private String substitute(String text, Ctx c) {
        if (text == null) return null;
        String period = pick(c.d.periodName(), c.primary);
        return text.replace("{student}", nz(c.d.studentName())).replace("{class}", nz(c.d.className()))
                .replace("{teacher}", nz(c.d.teacherName())).replace("{center}", nz(c.d.centerName()))
                .replace("{period}", nz(period))
                .replace("{date}", c.d.releasedOn() == null ? "" : c.d.releasedOn().format(DateTimeFormatter.ISO_LOCAL_DATE));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    // ───────────────────────── CSS ─────────────────────────

    private static String css(LayoutDocument doc, boolean rtl) {
        LayoutDocument.Page p = doc.page();
        String size = p.sizeOrDefault().equals("LETTER") ? "Letter" : "A4";
        String orient = p.orientationOrDefault().equals("LANDSCAPE") ? " landscape" : "";
        String color = doc.theme().colorOrDefault();
        double base = 11 * doc.theme().scaleOrDefault();
        String start = rtl ? "right" : "left";
        String end = rtl ? "left" : "right";
        return "@page{size:" + size + orient + ";margin:" + p.marginOrDefault() + "mm;}"
                + "body{font-family:'DejaVu Sans',sans-serif;font-size:" + base + "px;color:#1f2937;margin:0;}"
                + "table{width:100%;border-collapse:collapse;}"
                + ".hdr{margin-bottom:8px;}.hdr td{vertical-align:middle;}.hdr-logo{width:70px;}.logo{max-height:56px;max-width:64px;}"
                + ".banner{font-size:" + (base * 1.7) + "px;font-weight:bold;color:" + color + ";}"
                + ".center{font-size:" + base + "px;color:#6b7280;}"
                + ".period{display:inline-block;background:" + color + ";color:#fff;padding:3px 10px;border-radius:4px;font-weight:bold;margin:4px 0 10px 0;}"
                + ".sub{font-size:" + (base * 0.82) + "px;color:#6b7280;font-weight:normal;}"
                + ".info th{width:30%;text-align:" + start + ";color:#374151;padding:3px 6px;vertical-align:top;}.info td{padding:3px 6px;font-weight:bold;}"
                + ".sec{font-size:" + (base * 1.15) + "px;font-weight:bold;color:" + color + ";border-bottom:2px solid " + color + ";margin:14px 0 6px 0;padding-bottom:2px;}"
                + ".grid{margin-bottom:6px;}.grid th,.grid td{border:1px solid #d1d5db;padding:4px 6px;text-align:" + start + ";vertical-align:top;}"
                + ".grid thead th{background:" + color + ";color:#fff;}.grid thead .sub{color:#dbe4ff;}.grid tbody th{background:#f3f4f6;width:40%;font-weight:bold;}"
                + ".grid .val{width:28%;text-align:center;font-weight:bold;}"
                + ".box{border:1px solid #d1d5db;border-radius:4px;padding:8px;min-height:50px;line-height:1.5;}"
                + "ul{margin:2px 0 6px 0;padding-" + start + ":18px;}li{margin-bottom:2px;}"
                + ".rich{margin:10px 0;line-height:1.5;}"
                + ".sigs{margin-top:26px;}.sig{text-align:center;vertical-align:bottom;width:" + 30 + "%;padding:0 8px;}"
                + ".sig-img{max-height:46px;max-width:140px;}"
                + ".radar-chart{text-align:center;margin:4px 0 8px 0;}"
                + ".radar-grid th:first-child,.radar-grid td:first-child{width:7%;text-align:center;}.radar-grid .val{width:20%;}"
                + ".stack{margin:2px 0 4px 0;}.legend{margin-bottom:6px;}.legend td{border:none;padding:0 4px;}.sw{width:12px;height:12px;}"
                + ".bars td{padding:3px 6px;}.bar-label{width:26%;}.bar-cell{width:60%;}.bar{height:10px;background:" + color + ";}.bar-val{width:14%;text-align:" + end + ";font-weight:bold;}"
                + ".sig-space{height:48px;}.sig-line{border-top:1px solid #111827;}.sig-title{font-weight:bold;margin-top:3px;}.sig-name{margin-top:2px;}"
                + ".e-sign{margin-top:18px;border:1px solid #94a3b8;border-radius:5px;padding:8px;background:#f8fafc;page-break-inside:avoid;}"
                + ".e-sign-title{font-weight:bold;color:" + color + ";margin-bottom:5px;}.e-signers td{padding:3px 4px;vertical-align:top;}"
                + ".e-check{width:18px;color:#15803d;font-size:" + (base * 1.25) + "px;font-weight:bold;}.e-signers span{font-size:" + (base * 0.82) + "px;color:#475569;}"
                + ".e-proof{margin-top:5px;border-top:1px solid #cbd5e1;}.e-proof td{padding-top:6px;vertical-align:middle;font-size:" + (base * 0.78) + "px;}"
                + ".hash{font-family:monospace;word-break:break-all;}.e-qr{width:82px;text-align:center;color:#475569;}.e-qr img{width:68px;height:68px;}"
                + ".footer{margin-top:18px;font-size:" + (base * 0.85) + "px;color:#9ca3af;text-align:" + end + ";}";
    }

    private record Ctx(LayoutDocument doc, ReportLayoutData d, String primary, String secondary, boolean inline, boolean rtl) {
        String fallback(String key) {
            return lookup(primary, key);
        }
    }

    /** Nhãn hệ thống theo ngôn ngữ; thiếu thì rơi về tiếng Anh, rồi chính khoá. */
    private static String lookup(String lang, String key) {
        String value = lookupOrNull(lang, key);
        return value != null ? value : lookupOrNull("en", key) != null ? lookupOrNull("en", key) : key;
    }

    private static String lookupOrNull(String lang, String key) {
        String value = SYSTEM.getOrDefault(lang, SYSTEM.get("en")).get(key);
        return value != null ? value : EXTRA.getOrDefault(lang, EXTRA.get("en")).get(key);
    }

    // ───────────────────────── chữ hệ thống ─────────────────────────

    /** Nhãn cố định của renderer (không thuộc dữ liệu trung tâm) theo ngôn ngữ; ngôn ngữ lạ → tiếng Anh. */
    private static final Map<String, Map<String, String>> EXTRA = Map.of(
            "en", Map.ofEntries(Map.entry("RADAR", "Skills radar"), Map.entry("CURRENT", "This period"), Map.entry("PREVIOUS", "Previous"),
                    Map.entry("PLACEMENT", "Placement test"), Map.entry("CLASS_AVG", "Class average"), Map.entry("ATTENDANCE", "Attendance"), Map.entry("PRESENT", "Present"),
                    Map.entry("ABSENT", "Absent"), Map.entry("EXCUSED", "Excused"), Map.entry("PROGRESS", "Progress over time"), Map.entry("RANK", "Rank")),
            "vi", Map.ofEntries(Map.entry("RADAR", "Biểu đồ năng lực"), Map.entry("CURRENT", "Kỳ này"), Map.entry("PREVIOUS", "Kỳ trước"),
                    Map.entry("PLACEMENT", "Đầu vào"), Map.entry("CLASS_AVG", "Trung bình lớp"), Map.entry("ATTENDANCE", "Chuyên cần"), Map.entry("PRESENT", "Có mặt"),
                    Map.entry("ABSENT", "Vắng"), Map.entry("EXCUSED", "Có phép"), Map.entry("PROGRESS", "Tiến bộ qua các kỳ"), Map.entry("RANK", "Xếp hạng")),
            "zh", Map.ofEntries(Map.entry("RADAR", "能力雷达"), Map.entry("CURRENT", "本期"), Map.entry("PREVIOUS", "上一期"),
                    Map.entry("PLACEMENT", "入学测试"), Map.entry("CLASS_AVG", "班级平均"), Map.entry("ATTENDANCE", "出勤"), Map.entry("PRESENT", "出席"),
                    Map.entry("ABSENT", "缺席"), Map.entry("EXCUSED", "请假"), Map.entry("PROGRESS", "各期进步"), Map.entry("RANK", "排名")),
            "th", Map.ofEntries(Map.entry("RADAR", "เรดาร์ทักษะ"), Map.entry("CURRENT", "ช่วงนี้"), Map.entry("PREVIOUS", "ช่วงก่อน"),
                    Map.entry("PLACEMENT", "ทดสอบก่อนเรียน"), Map.entry("CLASS_AVG", "ค่าเฉลี่ยของชั้น"), Map.entry("ATTENDANCE", "การเข้าเรียน"), Map.entry("PRESENT", "มาเรียน"),
                    Map.entry("ABSENT", "ขาด"), Map.entry("EXCUSED", "ลา"), Map.entry("PROGRESS", "ความก้าวหน้าตามช่วง"), Map.entry("RANK", "อันดับ")),
            "id", Map.ofEntries(Map.entry("RADAR", "Radar keterampilan"), Map.entry("CURRENT", "Periode ini"), Map.entry("PREVIOUS", "Sebelumnya"),
                    Map.entry("PLACEMENT", "Tes penempatan"), Map.entry("CLASS_AVG", "Rata-rata kelas"), Map.entry("ATTENDANCE", "Kehadiran"), Map.entry("PRESENT", "Hadir"),
                    Map.entry("ABSENT", "Absen"), Map.entry("EXCUSED", "Izin"), Map.entry("PROGRESS", "Kemajuan antarperiode"), Map.entry("RANK", "Peringkat")),
            "ms", Map.ofEntries(Map.entry("RADAR", "Radar kemahiran"), Map.entry("CURRENT", "Tempoh ini"), Map.entry("PREVIOUS", "Sebelumnya"),
                    Map.entry("PLACEMENT", "Ujian penempatan"), Map.entry("CLASS_AVG", "Purata kelas"), Map.entry("ATTENDANCE", "Kehadiran"), Map.entry("PRESENT", "Hadir"),
                    Map.entry("ABSENT", "Tidak hadir"), Map.entry("EXCUSED", "Cuti"), Map.entry("PROGRESS", "Kemajuan antara tempoh"), Map.entry("RANK", "Kedudukan")),
            "fr", Map.ofEntries(Map.entry("RADAR", "Radar de compétences"), Map.entry("CURRENT", "Cette période"), Map.entry("PREVIOUS", "Précédente"),
                    Map.entry("PLACEMENT", "Test de niveau"), Map.entry("CLASS_AVG", "Moyenne de la classe"), Map.entry("ATTENDANCE", "Assiduité"), Map.entry("PRESENT", "Présent"),
                    Map.entry("ABSENT", "Absent"), Map.entry("EXCUSED", "Excusé"), Map.entry("PROGRESS", "Progression par période"), Map.entry("RANK", "Rang")),
            "ar", Map.ofEntries(Map.entry("RADAR", "مخطط المهارات"), Map.entry("CURRENT", "هذه الفترة"), Map.entry("PREVIOUS", "السابقة"),
                    Map.entry("PLACEMENT", "اختبار تحديد المستوى"), Map.entry("CLASS_AVG", "متوسط الصف"), Map.entry("ATTENDANCE", "الحضور"), Map.entry("PRESENT", "حاضر"),
                    Map.entry("ABSENT", "غائب"), Map.entry("EXCUSED", "بعذر"), Map.entry("PROGRESS", "التقدم عبر الفترات"), Map.entry("RANK", "الترتيب")));

    private static final Map<String, Map<String, String>> SYSTEM = Map.of(
            "en", sys("Report card", "Student", "Class", "Program", "Teacher", "Level", "Assessment", "Item", "Result", "Classification", "Teacher's comment", "Strengths", "Areas to improve", "Next steps"),
            "vi", sys("Học bạ", "Học viên", "Lớp", "Chương trình", "Giáo viên", "Trình độ", "Kết quả đánh giá", "Nội dung", "Kết quả", "Xếp loại", "Nhận xét của giáo viên", "Điểm mạnh", "Cần cải thiện", "Bước tiếp theo"),
            "zh", sys("成绩册", "学员", "班级", "课程", "教师", "级别", "评估结果", "项目", "结果", "评定", "教师评语", "优点", "待改进", "下一步"),
            "th", sys("สมุดรายงานผล", "นักเรียน", "ชั้นเรียน", "หลักสูตร", "ครู", "ระดับ", "ผลการประเมิน", "รายการ", "ผล", "การจัดระดับ", "ความเห็นของครู", "จุดแข็ง", "สิ่งที่ควรพัฒนา", "ขั้นตอนถัดไป"),
            "id", sys("Rapor", "Siswa", "Kelas", "Program", "Guru", "Tingkat", "Hasil penilaian", "Butir", "Hasil", "Klasifikasi", "Komentar guru", "Kekuatan", "Perlu ditingkatkan", "Langkah berikutnya"),
            "ms", sys("Laporan kemajuan", "Murid", "Kelas", "Program", "Guru", "Tahap", "Keputusan penilaian", "Item", "Keputusan", "Klasifikasi", "Komen guru", "Kekuatan", "Perlu diperbaiki", "Langkah seterusnya"),
            "fr", sys("Bulletin", "Élève", "Classe", "Programme", "Enseignant", "Niveau", "Résultats de l’évaluation", "Élément", "Résultat", "Classification", "Appréciation de l’enseignant", "Points forts", "Axes de progrès", "Prochaines étapes"),
            "ar", sys("بطاقة التقدم", "الطالب", "الصف", "البرنامج", "المعلم", "المستوى", "نتائج التقييم", "البند", "النتيجة", "التصنيف", "ملاحظات المعلم", "نقاط القوة", "مجالات التحسين", "الخطوات التالية"));

    private static Map<String, String> sys(String report, String student, String cls, String program, String teacher, String level,
                                           String grades, String item, String result, String classification, String comment,
                                           String strengths, String improvements, String nextSteps) {
        return Map.ofEntries(Map.entry("REPORT", report), Map.entry("STUDENT", student), Map.entry("CLASS", cls),
                Map.entry("PROGRAM", program), Map.entry("TEACHER", teacher), Map.entry("LEVEL", level), Map.entry("GRADES", grades),
                Map.entry("ITEM", item), Map.entry("RESULT", result), Map.entry("CLASSIFICATION", classification),
                Map.entry("COMMENT", comment), Map.entry("STRENGTHS", strengths), Map.entry("IMPROVEMENTS", improvements),
                Map.entry("NEXT_STEPS", nextSteps));
    }
}
