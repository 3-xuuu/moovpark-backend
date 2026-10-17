package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.assessment.ReportSignature;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Row;
import org.springframework.beans.factory.annotation.Autowired;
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
public class ReportLayoutPdfService {

    /** Ngôn ngữ viết phải sang trái: layout {@code direction = AUTO} tự bật RTL khi ngôn ngữ chính thuộc nhóm này. */
    static final Set<String> RTL_LANGS = Set.of("ar", "he", "fa", "ur");

    /** Ngày sinh in dạng dd/MM/yyyy như học bạ giấy. */
    private static final DateTimeFormatter BIRTH_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PdfRenderSupport pdf;
    private final QRCodeService qrCodeService;

    @Value("${app.backend.public-base-url}")
    private String publicBaseUrl;

    @Autowired
    public ReportLayoutPdfService(PdfRenderSupport pdf, QRCodeService qrCodeService) {
        this.pdf = pdf;
        this.qrCodeService = qrCodeService;
    }

    ReportLayoutPdfService(PdfRenderSupport pdf) {
        this(pdf, new QRCodeServiceImpl());
    }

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

    /** Thanh tiêu đề màu chủ đạo "Học bạ (Học kỳ 1)", dưới là khung trung tâm (logo + tên) viền mảnh — như phiếu giấy. */
    private void header(StringBuilder sb, Block b, Ctx c) {
        sb.append("<div class=\"title-bar\">").append(bilingual(b.title(), c.fallback("REPORT"), c));
        String period = pick(c.d.periodName(), c.primary);
        if (period != null) {
            sb.append(" (").append(esc(period));
            String second = c.secondary == null ? null : pick(c.d.periodName(), c.secondary);
            if (second != null && !second.equals(period)) sb.append(" / ").append(esc(second));
            sb.append(")");
        }
        sb.append("</div>");
        String logo = pdf.resolveImageSrc(c.doc.theme().logoUrl());
        if (logo == null && c.d.centerName() == null) return;
        sb.append("<table class=\"school\"><tr>");
        if (logo != null) sb.append("<td class=\"school-logo\"><img class=\"logo\" src=\"").append(esc(logo)).append("\" /></td>");
        sb.append("<td class=\"school-name\">").append(c.d.centerName() == null ? "" : esc(c.d.centerName())).append("</td></tr></table>");
    }

    /** Khung xám căn giữa: tên học viên in lớn, bên dưới ngày sinh / lớp / giáo viên… như phần định danh của học bạ giấy. */
    private void studentInfo(StringBuilder sb, Block b, Ctx c) {
        sb.append("<div class=\"student-box\">");
        if (c.d.studentName() != null && !c.d.studentName().isBlank()) {
            sb.append("<div class=\"stu-name\">").append(esc(c.d.studentName())).append("</div>");
        }
        sb.append("<table class=\"info\">");
        infoRow(sb, c, "BIRTH", c.d.studentBirthDate() == null ? null : c.d.studentBirthDate().format(BIRTH_DATE));
        infoRow(sb, c, "CLASS", c.d.className());
        infoRow(sb, c, "PROGRAM", c.d.programName());
        infoRow(sb, c, "TEACHER", c.d.teacherName());
        infoRow(sb, c, "LEVEL", c.d.level());
        // Hạng chỉ có khi quyền riêng tư cho phép và lớp đủ đông (ReportInsightsService); null thì không hiện gì.
        if (c.d.rank() != null && c.d.classSize() != null) infoRow(sb, c, "RANK", c.d.rank() + " / " + c.d.classSize());
        sb.append("</table></div>");
    }

    private void infoRow(StringBuilder sb, Ctx c, String key, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<tr><th>").append(system(key, c)).append("</th><td>").append(esc(value)).append("</td></tr>");
    }

    /**
     * Bảng điểm kiểu học bạ giấy: bảng chú giải mức (mã · màu · khoảng điểm · nhãn) ở đầu, rồi mỗi môn (mục cấp 1) là một thanh màu
     * chủ đạo kèm ô kết quả, các tiêu chí con của môn nằm dưới trong bảng viền mảnh với ô kết quả tô theo màu mức. Ô kết quả của
     * thanh môn và của tiêu chí cùng rộng 18% nên thẳng hàng; ghi chú môn (giáo viên + nhận xét) trải hết bề ngang.
     */
    private void gradeTable(StringBuilder sb, Block b, Ctx c) {
        legend(sb, c);
        sectionTitle(sb, b, c, "GRADES");
        if (c.d.items().isEmpty()) return;
        boolean average = b.columns().contains("classAverage") && c.d.items().stream().anyMatch(r -> r.average() != null);
        if (average) {
            sb.append("<table class=\"cols\"><tr><td class=\"c-label\"></td><td class=\"c-val col-h\">").append(system("RESULT", c))
                    .append("</td><td class=\"c-val col-h\">").append(system("CLASS_AVG", c)).append("</td></tr></table>");
        }
        List<Row> rows = c.d.items();
        int i = 0;
        while (i < rows.size()) {
            Row subject = rows.get(i++);
            sb.append("<table class=\"subj\"><tr><td class=\"s-name\">").append(bilingual(subject.label(), "", c)).append("</td>");
            sb.append(valueCell(subject, "s-val", c, true));
            if (average) sb.append("<td class=\"s-avg\">").append(subject.average() == null ? "" : esc(subject.average())).append("</td>");
            sb.append("</tr></table>");
            // Các dòng con (depth >= 1) tới môn kế tiếp thuộc môn này.
            int from = i;
            while (i < rows.size() && rows.get(i).depth() > 0) i++;
            if (i > from) criteria(sb, rows.subList(from, i), average, c);
        }
    }

    private void criteria(StringBuilder sb, List<Row> rows, boolean average, Ctx c) {
        sb.append("<table class=\"crit\">");
        for (Row r : rows) {
            if (r.note()) {
                // Ghi chú môn (giáo viên + nhận xét) là câu chữ dài: một ô trải hết bề ngang thay vì nhét vào cột kết quả hẹp.
                String by = bilingual(r.label(), "", c);
                sb.append("<tr><td class=\"c-text\" colspan=\"").append(average ? 3 : 2).append("\">")
                        .append(by.isBlank() ? "" : "<b>" + by + ":</b> ").append(esc(r.value()).replace("\n", "<br/>")).append("</td></tr>");
                continue;
            }
            int indent = 8 + Math.max(0, r.depth() - 1) * 14;
            sb.append("<tr><td class=\"c-label\" style=\"padding-").append(c.rtl ? "right" : "left").append(":").append(indent).append("px;\">")
                    .append(bilingual(r.label(), "", c)).append("</td>").append(valueCell(r, "c-val", c, false));
            if (average) sb.append("<td class=\"c-val c-avg\">").append(r.average() == null ? "" : esc(r.average())).append("</td>");
            sb.append("</tr>");
        }
        sb.append("</table>");
    }

    /** Ô kết quả: tô màu mức (chữ đen / trắng tuỳ độ sáng nền); không có màu thì nền trắng, chữ thường. */
    private static String valueCell(Row r, String cssClass, Ctx c, boolean onBar) {
        String color = safeColor(r.color());
        String style = color != null ? " style=\"background:" + color + ";color:" + textOn(color) + ";\""
                : onBar ? " style=\"background:#ffffff;color:#1f2937;\"" : "";
        return "<td class=\"" + cssClass + "\"" + style + ">" + esc(r.value()) + "</td>";
    }

    /**
     * Bảng chú giải mức của từng thang đang dùng: mỗi mức là ô mã tô màu + nhãn, khoảng điểm in nhỏ bên dưới; hai mức một hàng cho
     * gọn (thang 4–6 mức chỉ chiếm 2–3 dòng). Không có thang xếp mức thì bỏ qua.
     */
    private void legend(StringBuilder sb, Ctx c) {
        List<ReportLayoutData.Legend> legends = c.d.legend();
        for (ReportLayoutData.Legend legend : legends) {
            if (legend.levels().isEmpty()) continue;
            String name = legends.size() > 1 ? bilingualOrNull(legend.name(), c) : null;
            sb.append("<div class=\"sec\">").append(system("LEGEND", c)).append(name == null ? "" : " &#8211; " + name).append("</div>");
            sb.append("<table class=\"lg\">");
            List<ReportLayoutData.LegendLevel> levels = legend.levels();
            for (int i = 0; i < levels.size(); i += 2) {
                sb.append("<tr>");
                legendLevel(sb, levels.get(i), c);
                if (i + 1 < levels.size()) legendLevel(sb, levels.get(i + 1), c);
                else sb.append("<td class=\"lg-chip lg-empty\"></td><td class=\"lg-text\"></td>");
                sb.append("</tr>");
            }
            sb.append("</table>");
        }
    }

    private void legendLevel(StringBuilder sb, ReportLayoutData.LegendLevel level, Ctx c) {
        String color = safeColor(level.color());
        sb.append("<td class=\"lg-chip\"");
        if (color != null) sb.append(" style=\"background:").append(color).append(";color:").append(textOn(color)).append(";\"");
        sb.append(">").append(esc(level.code())).append("</td><td class=\"lg-text\">").append(bilingual(level.label(), "", c));
        if (level.range() != null) sb.append("<div class=\"lg-range\">").append(esc(level.range())).append("</div>");
        sb.append("</td>");
    }

    /** Màu chỉ được chèn vào CSS khi đúng dạng {@code #rrggbb}; sai dạng thì coi như không có màu (không làm hỏng cả PDF). */
    private static String safeColor(String color) {
        return color != null && color.matches("#[0-9a-fA-F]{6}") ? color : null;
    }

    /** Chữ đen trên nền sáng, trắng trên nền tối (ngưỡng độ sáng cảm nhận) để ô màu mức luôn đọc được. */
    private static String textOn(String hex) {
        int rgb = Integer.parseInt(hex.substring(1), 16);
        double luminance = 0.299 * (rgb >> 16 & 0xFF) + 0.587 * (rgb >> 8 & 0xFF) + 0.114 * (rgb & 0xFF);
        return luminance > 150 ? "#111827" : "#ffffff";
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
        sb.append("</tr></table><div class=\"att-legend\">");
        legendItem(sb, "#16a34a", system("PRESENT", c) + ": <b>" + a.present() + "</b>");
        legendItem(sb, "#f59e0b", system("EXCUSED", c) + ": <b>" + a.excused() + "</b>");
        legendItem(sb, "#dc2626", system("ABSENT", c) + ": <b>" + a.absent() + "</b>");
        sb.append("</div>");
    }

    /** Điểm chung của học viên qua các kỳ (cần từ hai kỳ trở lên mới gọi là tiến bộ). */
    private void progress(StringBuilder sb, Block b, Ctx c) {
        List<ReportLayoutData.ProgressPoint> points = c.d.progress();
        if (points.size() < 2) return;
        sectionTitle(sb, b, c, "PROGRESS");
        sb.append("<table class=\"bars\">");
        for (ReportLayoutData.ProgressPoint p : points) {
            int width = (int) Math.round(Math.max(0, Math.min(1, p.value())) * 100);
            sb.append("<tr><td class=\"bar-label\">").append(bilingual(p.period(), "", c)).append("</td><td class=\"bar-cell\"><div class=\"track\"><div class=\"bar\" style=\"width:")
                    .append(width).append("%;\"></div></div></td><td class=\"bar-val\">").append(percent(p.value())).append("</td></tr>");
        }
        sb.append("</table>");
    }

    private static void stackCell(StringBuilder sb, int part, int total, String color) {
        if (part <= 0) return;
        sb.append("<td style=\"width:").append(Math.max(1, Math.round(part * 100.0 / total))).append("%;background:").append(color)
                .append(";height:10px;font-size:1px;\">&#160;</td>");
    }

    private static void legendItem(StringBuilder sb, String color, String text) {
        sb.append("<span class=\"att-item\">").append(swatch(color)).append(text).append("</span>");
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

    /** "Nhận xét chung": thanh san hô + khung hồng nhạt như phần Appréciation générale của học bạ giấy. */
    private void comment(StringBuilder sb, Block b, Ctx c) {
        sectionTitle(sb, b, c, "COMMENT", "sec-appr");
        sb.append("<div class=\"box appr\">").append(esc(c.d.comment() == null ? "" : c.d.comment()).replace("\n", "<br/>")).append("</div>");
    }

    /**
     * Điểm mạnh / cần cải thiện / bước tiếp theo: các thẻ nền nhạt đặt cạnh nhau (xanh lá / vàng / xanh dương), mỗi ý một dòng có
     * chấm màu. Không dùng {@code <ul>}: chấm đầu dòng mặc định của renderer lệch dòng và to bất thường với DejaVu.
     */
    private void highlights(StringBuilder sb, Block b, Ctx c) {
        List<String[]> cards = new java.util.ArrayList<>();
        for (String[] spec : new String[][] {{"STRENGTHS", "hl-good"}, {"IMPROVEMENTS", "hl-work"}, {"NEXT_STEPS", "hl-next"}}) {
            List<String> items = switch (spec[0]) {
                case "STRENGTHS" -> c.d.strengths();
                case "IMPROVEMENTS" -> c.d.improvements();
                default -> c.d.nextSteps();
            };
            if (items == null || items.isEmpty()) continue;
            StringBuilder card = new StringBuilder();
            card.append("<div class=\"hl-title\">").append(system(spec[0], c)).append("</div>");
            for (String item : items) card.append("<div class=\"hl-item\"><span class=\"hl-dot\">&#9679;</span> ").append(esc(item)).append("</div>");
            cards.add(new String[] {spec[1], card.toString()});
        }
        if (cards.isEmpty()) return;
        sectionTitle(sb, b, c, null);
        sb.append("<table class=\"hl\"><tr>");
        for (String[] card : cards) {
            sb.append("<td class=\"").append(card[0]).append("\" style=\"width:").append(100 / cards.size()).append("%;\">")
                    .append(card[1]).append("</td>");
        }
        sb.append("</tr></table>");
    }

    /**
     * Phần trao đổi với gia đình: thanh vàng cam (chỉ khi khối có tiêu đề, để khối ký nội bộ không bị gắn nhầm nhãn), dưới là các ô
     * màu kem — mỗi ô một người ký: tên chức danh ở trên, chỗ ký / con dấu ở giữa, họ tên ở dưới.
     */
    private void signatures(StringBuilder sb, Block b, Ctx c) {
        if (b.signers().isEmpty()) return;
        String title = bilingualOrNull(b.title(), c);
        if (title != null) sb.append("<div class=\"sec sec-family\">").append(title).append("</div>");
        List<LayoutDocument.Signer> boxes = new java.util.ArrayList<>(b.signers());
        // Layout không có ô nào cho học vụ / giám đốc mà phiếu đã được duyệt: thêm ô ở khối ký cuối để chữ ký duyệt không bị mất.
        if (isLastSignaturesBlock(c, b) && !layoutHasApproverBox(c) && c.d.signatures().stream().anyMatch(x -> "APPROVE".equals(x.action()))) {
            boxes.add(new LayoutDocument.Signer(Map.of("en", "Academic / Director", "vi", "Học vụ / Giám đốc"), null, null, "APPROVER"));
        }
        sb.append("<table class=\"sigs\"><tr>");
        for (LayoutDocument.Signer s : boxes) {
            String image = s.imageUrl() == null ? null : pdf.resolveImageSrc(s.imageUrl());
            // Chữ ký điện tử do server điền theo vai trò của ô; người soạn layout chỉ chọn ô nào nhận, không sửa được danh tính.
            ReportSignature e = electronicSignatureFor(s, c.d.signatures());
            // Ô không đặt tiêu đề mà là ô duyệt (vd ô thứ ba trong layout cũ): hiện tiêu đề mặc định thay vì để trống.
            String boxTitle = hasTitle(s) ? bilingual(s.title(), "", c)
                    : "APPROVER".equals(signerRole(s)) ? esc("vi".equals(c.primary) ? "Học vụ / Giám đốc" : "Academic / Director") : "";
            sb.append("<td class=\"sig\" style=\"width:").append(100 / boxes.size()).append("%;\"><div class=\"sig-title\">").append(boxTitle).append("</div><div class=\"sig-space\">");
            if (image != null) sb.append("<img class=\"sig-img\" src=\"").append(esc(image)).append("\" />");
            if (e != null) {
                // Nét ký tay do chính máy chủ dựng (SignatureInk) nên chỉ nhận đúng data URI PNG, không nhận URL ngoài.
                if (e.imageUrl() != null && e.imageUrl().startsWith("data:image/png;base64,")) {
                    sb.append("<img class=\"sig-img sig-ink\" src=\"").append(esc(e.imageUrl())).append("\" />");
                }
                sb.append("<div class=\"sig-e\"><span class=\"sig-e-mark\">&#10003; ").append(esc(audit(c.primary, "signed"))).append("</span>")
                        .append(" <span class=\"sig-e-time\">")
                        .append(esc(e.signedAt() == null ? "" : e.signedAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))))
                        .append("</span></div>");
            }
            sb.append("</div>");
            // Có chữ ký điện tử thì dòng tên là người thực sự đã ký, thay cho tên gõ sẵn trong layout.
            String name = e != null ? e.name() : s.name();
            if (name != null && !name.isBlank()) sb.append("<div class=\"sig-name\">").append(esc(name)).append("</div>");
            sb.append("</td>");
        }
        sb.append("</tr></table>");
    }

    private static boolean hasTitle(LayoutDocument.Signer s) {
        return s.title() != null && s.title().values().stream().anyMatch(v -> v != null && !v.isBlank());
    }

    private static boolean layoutHasApproverBox(Ctx c) {
        return c.doc().blocks().stream().filter(x -> "SIGNATURES".equals(x.type()))
                .anyMatch(x -> x.signers().stream().anyMatch(s -> "APPROVER".equals(signerRole(s))));
    }

    private static boolean isLastSignaturesBlock(Ctx c, Block b) {
        Block last = null;
        for (Block x : c.doc().blocks()) if ("SIGNATURES".equals(x.type())) last = x;
        return last == b;
    }

    /**
     * Chọn chữ ký điện tử cho một ô ký: ô giáo viên lấy chữ ký NỘP, ô học vụ / giám đốc lấy chữ ký DUYỆT của bước cuối.
     * Trả null nếu ô không thuộc hai vai trò này (vd phụ huynh) hoặc phiếu chưa được ký bước tương ứng.
     */
    static ReportSignature electronicSignatureFor(LayoutDocument.Signer signer, List<ReportSignature> signatures) {
        if (signatures == null || signatures.isEmpty()) return null;
        String role = signerRole(signer);
        if ("TEACHER".equals(role)) {
            return signatures.stream().filter(s -> "SUBMIT".equals(s.action())).reduce((x, y) -> y).orElse(null);
        }
        if ("APPROVER".equals(role)) {
            return signatures.stream().filter(s -> "APPROVE".equals(s.action()))
                    .max(java.util.Comparator.comparingInt(ReportSignature::approvalStep)).orElse(null);
        }
        return null;
    }

    /** Vai trò khai báo trong layout; nếu trống thì đoán từ tiêu đề để layout tạo trước khi có chữ ký điện tử vẫn chạy. */
    static String signerRole(LayoutDocument.Signer signer) {
        String explicit = signer.role() == null ? "" : signer.role().trim().toUpperCase(Locale.ROOT);
        if (explicit.equals("TEACHER") || explicit.equals("APPROVER") || explicit.equals("NONE")) return explicit;
        // Ô không có tiêu đề (vd ô thứ ba của layout cũ) là ô dành cho người duyệt.
        if (!hasTitle(signer)) return "APPROVER";
        String text = String.join(" ", signer.title().values()).toLowerCase(Locale.ROOT);
        if (text.contains("phụ huynh") || text.contains("parent") || text.contains("guardian")) return "NONE";
        if (text.contains("giáo viên") || text.contains("teacher")) return "TEACHER";
        if (text.contains("học vụ") || text.contains("academic") || text.contains("giám đốc") || text.contains("director")
                || text.contains("chủ trung tâm") || text.contains("owner") || text.contains("hiệu trưởng") || text.contains("principal")) {
            return "APPROVER";
        }
        return "NONE";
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
            case "signed" -> vi ? "Đã ký điện tử" : "Signed electronically";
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
        sectionTitle(sb, b, c, defaultKey, null);
    }

    /** Thanh tiêu đề khối; {@code accent} là lớp CSS đổi màu thanh (khác màu chủ đạo), null = màu chủ đạo. */
    private void sectionTitle(StringBuilder sb, Block b, Ctx c, String defaultKey, String accent) {
        String custom = bilingualOrNull(b.title(), c);
        if (custom == null && defaultKey == null) return;
        sb.append("<div class=\"sec").append(accent == null ? "" : " " + accent).append("\">")
                .append(custom != null ? custom : system(defaultKey, c)).append("</div>");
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
        // line-height cố định: chuỗi font dự phòng có Noto Sans SC (ascent / descent lớn) nên "normal" làm mọi dòng cao gần gấp đôi.
        return "@page{size:" + size + orient + ";margin:" + p.marginOrDefault() + "mm;}"
                + "body{font-family:'DejaVu Sans',sans-serif;font-size:" + base + "px;line-height:1.35;color:#1f2937;margin:0;}"
                + "table{width:100%;border-collapse:collapse;}"
                // tiêu đề + trung tâm
                + ".title-bar{background:" + color + ";color:#fff;text-align:center;font-size:" + (base * 1.45) + "px;font-weight:bold;padding:7px 10px;border-radius:4px;margin-bottom:6px;letter-spacing:0.3px;}"
                + ".title-bar .sub{color:#dbe4ff;}"
                + ".school{border:1px solid #d1d5db;border-radius:4px;margin-bottom:6px;}.school td{padding:5px 10px;vertical-align:middle;}"
                + ".school-logo{width:70px;}.logo{max-height:52px;max-width:64px;}.school-name{font-size:" + (base * 1.1) + "px;font-weight:bold;color:#374151;}"
                + ".sub{font-size:" + (base * 0.82) + "px;color:#6b7280;font-weight:normal;}"
                // học viên
                + ".student-box{background:#e8eaed;text-align:center;padding:8px 10px 6px 10px;margin:0 0 4px 0;border-radius:4px;}"
                + ".stu-name{font-size:" + (base * 1.45) + "px;font-weight:bold;color:" + color + ";margin-bottom:2px;}"
                + ".info th{width:50%;text-align:" + end + ";color:#4b5563;font-weight:normal;padding:1px 6px;vertical-align:top;}.info td{text-align:" + start + ";padding:1px 6px;font-weight:bold;}"
                // thanh tiêu đề khối
                + ".sec{page-break-after:avoid;background:" + color + ";color:#fff;font-size:" + (base * 1.02) + "px;font-weight:bold;border-radius:4px;margin:12px 0 5px 0;padding:4px 10px;}"
                + ".sec .sub{color:#e5e7eb;}.sec-appr{background:#e0806a;}.sec-family{background:#f0b04a;}"
                // chú giải mức
                + ".lg{border-collapse:separate;border-spacing:0 3px;}.lg td{vertical-align:middle;}"
                + ".lg-chip{width:9%;text-align:center;font-weight:bold;background:#e5e7eb;padding:4px 2px;border-radius:3px;}.lg-empty{background:#ffffff;}"
                + ".lg-text{width:41%;padding:2px 10px;}.lg-range{font-size:" + (base * 0.82) + "px;color:#6b7280;}"
                // bảng điểm
                + ".cols{table-layout:fixed;}.cols .c-val{width:18%;}.col-h{font-size:" + (base * 0.8) + "px;color:#6b7280;text-align:center;padding:0 0 1px 0;}"
                + ".subj{table-layout:fixed;margin-top:7px;page-break-after:avoid;}.subj td{background:" + color + ";color:#fff;font-weight:bold;padding:4px 10px;}"
                + ".subj .s-val{width:18%;text-align:center;border-" + start + ":2px solid #fff;}.subj .s-avg{width:18%;text-align:center;border-" + start + ":2px solid #fff;font-weight:normal;}"
                + ".subj .sub{color:#dbe4ff;}"
                + ".crit{border:1px solid #d1d5db;border-top:none;}.crit tr{page-break-inside:avoid;}.crit td{border-top:1px solid #e5e7eb;padding:3px 8px;vertical-align:middle;}"
                + ".crit .c-val{width:18%;text-align:center;font-weight:bold;}.crit .c-avg{color:#4b5563;font-weight:normal;}"
                + ".crit .c-text{text-align:" + start + ";color:#4b5563;background:#f9fafb;font-size:" + (base * 0.92) + "px;}"
                // bảng cặp nhãn – giá trị (xếp loại, trường tuỳ biến) và bảng radar
                + ".grid{margin-bottom:4px;}.grid th,.grid td{border:1px solid #e5e7eb;padding:3px 8px;text-align:" + start + ";vertical-align:top;}"
                + ".grid thead th{background:#f3f4f6;color:#374151;font-size:" + (base * 0.9) + "px;}.grid tbody th{background:#f9fafb;width:40%;font-weight:normal;color:#4b5563;}"
                + ".grid td{font-weight:bold;}.grid .val{width:20%;text-align:center;}"
                + ".radar-chart{text-align:center;margin:2px 0 4px 0;}"
                + ".radar-grid td{font-weight:normal;}.radar-grid .val{font-weight:bold;}.radar-grid th:first-child,.radar-grid td:first-child{width:6%;text-align:center;color:#9ca3af;}"
                // nhận xét chung
                + ".box{border:1px solid #d1d5db;border-radius:4px;padding:8px 10px;min-height:44px;line-height:1.5;}.appr{background:#fbe3df;border-color:#efc3ba;}"
                // điểm mạnh / cần cải thiện / bước tiếp theo
                + ".hl{border-collapse:separate;border-spacing:6px 0;margin:8px 0 2px 0;}.hl td{vertical-align:top;padding:7px 9px;border-radius:4px;}"
                + ".hl-title{font-weight:bold;margin-bottom:3px;}.hl-item{margin-bottom:2px;}.hl-dot{font-size:" + (base * 0.7) + "px;}"
                + ".hl-good{background:#ecfdf5;border:1px solid #a7f3d0;}.hl-good .hl-title,.hl-good .hl-dot{color:#047857;}"
                + ".hl-work{background:#fffbeb;border:1px solid #fde68a;}.hl-work .hl-title,.hl-work .hl-dot{color:#b45309;}"
                + ".hl-next{background:#eff6ff;border:1px solid #bfdbfe;}.hl-next .hl-title,.hl-next .hl-dot{color:" + color + ";}"
                + ".rich{margin:10px 0;line-height:1.5;}"
                // chuyên cần + tiến bộ
                + ".stack{margin:4px 0 4px 0;}.att-legend{color:#374151;}.att-item{margin-" + end + ":18px;}"
                + ".bars td{padding:3px 6px;vertical-align:middle;}.bar-label{width:26%;}.bar-cell{width:60%;}"
                + ".track{background:#e5e7eb;height:9px;border-radius:5px;}.bar{height:9px;border-radius:5px;background:" + color + ";}"
                + ".bar-val{width:14%;text-align:" + end + ";font-weight:bold;}"
                // trao đổi với gia đình
                + ".sigs{border-collapse:separate;border-spacing:6px 0;margin-top:2px;page-break-inside:avoid;}"
                + ".sig{background:#fdebd3;border:1px solid #f0d3a5;border-radius:4px;text-align:" + start + ";vertical-align:top;padding:6px 8px;}"
                + ".sig-title{font-size:" + (base * 0.9) + "px;font-weight:bold;color:#92400e;}.sig-space{height:66px;text-align:center;}"
                + ".sig-img{max-height:46px;max-width:140px;}.sig-ink{display:block;margin:0 auto;}.sig-e{padding-top:2px;color:#15803d;font-weight:bold;font-size:" + (base * 0.8) + "px;}.sig-e-time{font-weight:normal;font-size:" + (base * 0.8) + "px;color:#475569;}.sig-name{font-weight:bold;text-align:center;border-top:1px dotted #d6a96a;padding-top:2px;}"
                + ".e-sign{margin-top:18px;border:1px solid #94a3b8;border-radius:5px;padding:8px;background:#f8fafc;page-break-inside:avoid;}"
                + ".e-sign-title{font-weight:bold;color:" + color + ";margin-bottom:5px;}.e-signers td{padding:3px 4px;vertical-align:top;}"
                + ".e-check{width:18px;color:#15803d;font-size:" + (base * 1.25) + "px;font-weight:bold;}.e-signers span{font-size:" + (base * 0.82) + "px;color:#475569;}"
                + ".e-proof{margin-top:5px;border-top:1px solid #cbd5e1;}.e-proof td{padding-top:6px;vertical-align:middle;font-size:" + (base * 0.78) + "px;}"
                + ".hash{font-family:monospace;word-break:break-all;}.e-qr{width:82px;text-align:center;color:#475569;}.e-qr img{width:68px;height:68px;}"
                + ".footer{margin-top:14px;font-size:" + (base * 0.85) + "px;color:#9ca3af;text-align:" + end + ";}";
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
                    Map.entry("ABSENT", "Absent"), Map.entry("EXCUSED", "Excused"), Map.entry("PROGRESS", "Progress over time"), Map.entry("RANK", "Rank"),
                    Map.entry("BIRTH", "Date of birth"), Map.entry("LEGEND", "Grading codes")),
            "vi", Map.ofEntries(Map.entry("RADAR", "Biểu đồ năng lực"), Map.entry("CURRENT", "Kỳ này"), Map.entry("PREVIOUS", "Kỳ trước"),
                    Map.entry("PLACEMENT", "Đầu vào"), Map.entry("CLASS_AVG", "Trung bình lớp"), Map.entry("ATTENDANCE", "Chuyên cần"), Map.entry("PRESENT", "Có mặt"),
                    Map.entry("ABSENT", "Vắng"), Map.entry("EXCUSED", "Có phép"), Map.entry("PROGRESS", "Tiến bộ qua các kỳ"), Map.entry("RANK", "Xếp hạng"),
                    Map.entry("BIRTH", "Ngày sinh"), Map.entry("LEGEND", "Bảng mã đánh giá")),
            "zh", Map.ofEntries(Map.entry("RADAR", "能力雷达"), Map.entry("CURRENT", "本期"), Map.entry("PREVIOUS", "上一期"),
                    Map.entry("PLACEMENT", "入学测试"), Map.entry("CLASS_AVG", "班级平均"), Map.entry("ATTENDANCE", "出勤"), Map.entry("PRESENT", "出席"),
                    Map.entry("ABSENT", "缺席"), Map.entry("EXCUSED", "请假"), Map.entry("PROGRESS", "各期进步"), Map.entry("RANK", "排名"),
                    Map.entry("BIRTH", "出生日期"), Map.entry("LEGEND", "评分编码")),
            "th", Map.ofEntries(Map.entry("RADAR", "เรดาร์ทักษะ"), Map.entry("CURRENT", "ช่วงนี้"), Map.entry("PREVIOUS", "ช่วงก่อน"),
                    Map.entry("PLACEMENT", "ทดสอบก่อนเรียน"), Map.entry("CLASS_AVG", "ค่าเฉลี่ยของชั้น"), Map.entry("ATTENDANCE", "การเข้าเรียน"), Map.entry("PRESENT", "มาเรียน"),
                    Map.entry("ABSENT", "ขาด"), Map.entry("EXCUSED", "ลา"), Map.entry("PROGRESS", "ความก้าวหน้าตามช่วง"), Map.entry("RANK", "อันดับ"),
                    Map.entry("BIRTH", "วันเกิด"), Map.entry("LEGEND", "รหัสการประเมิน")),
            "id", Map.ofEntries(Map.entry("RADAR", "Radar keterampilan"), Map.entry("CURRENT", "Periode ini"), Map.entry("PREVIOUS", "Sebelumnya"),
                    Map.entry("PLACEMENT", "Tes penempatan"), Map.entry("CLASS_AVG", "Rata-rata kelas"), Map.entry("ATTENDANCE", "Kehadiran"), Map.entry("PRESENT", "Hadir"),
                    Map.entry("ABSENT", "Absen"), Map.entry("EXCUSED", "Izin"), Map.entry("PROGRESS", "Kemajuan antarperiode"), Map.entry("RANK", "Peringkat"),
                    Map.entry("BIRTH", "Tanggal lahir"), Map.entry("LEGEND", "Kode penilaian")),
            "ms", Map.ofEntries(Map.entry("RADAR", "Radar kemahiran"), Map.entry("CURRENT", "Tempoh ini"), Map.entry("PREVIOUS", "Sebelumnya"),
                    Map.entry("PLACEMENT", "Ujian penempatan"), Map.entry("CLASS_AVG", "Purata kelas"), Map.entry("ATTENDANCE", "Kehadiran"), Map.entry("PRESENT", "Hadir"),
                    Map.entry("ABSENT", "Tidak hadir"), Map.entry("EXCUSED", "Cuti"), Map.entry("PROGRESS", "Kemajuan antara tempoh"), Map.entry("RANK", "Kedudukan"),
                    Map.entry("BIRTH", "Tarikh lahir"), Map.entry("LEGEND", "Kod penilaian")),
            "fr", Map.ofEntries(Map.entry("RADAR", "Radar de compétences"), Map.entry("CURRENT", "Cette période"), Map.entry("PREVIOUS", "Précédente"),
                    Map.entry("PLACEMENT", "Test de niveau"), Map.entry("CLASS_AVG", "Moyenne de la classe"), Map.entry("ATTENDANCE", "Assiduité"), Map.entry("PRESENT", "Présent"),
                    Map.entry("ABSENT", "Absent"), Map.entry("EXCUSED", "Excusé"), Map.entry("PROGRESS", "Progression par période"), Map.entry("RANK", "Rang"),
                    Map.entry("BIRTH", "Né(e) le"), Map.entry("LEGEND", "Codage du système de notation")),
            "ar", Map.ofEntries(Map.entry("RADAR", "مخطط المهارات"), Map.entry("CURRENT", "هذه الفترة"), Map.entry("PREVIOUS", "السابقة"),
                    Map.entry("PLACEMENT", "اختبار تحديد المستوى"), Map.entry("CLASS_AVG", "متوسط الصف"), Map.entry("ATTENDANCE", "الحضور"), Map.entry("PRESENT", "حاضر"),
                    Map.entry("ABSENT", "غائب"), Map.entry("EXCUSED", "بعذر"), Map.entry("PROGRESS", "التقدم عبر الفترات"), Map.entry("RANK", "الترتيب"),
                    Map.entry("BIRTH", "تاريخ الميلاد"), Map.entry("LEGEND", "رموز التقييم")));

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
