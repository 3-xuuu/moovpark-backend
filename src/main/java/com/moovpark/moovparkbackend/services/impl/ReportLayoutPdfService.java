package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.assessment.LayoutDocument;
import com.moovpark.moovparkbackend.assessment.LayoutDocument.Block;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.services.ReportLayoutData;
import com.moovpark.moovparkbackend.services.ReportLayoutData.Row;
import lombok.RequiredArgsConstructor;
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
        sb.append("</table>");
    }

    private void infoRow(StringBuilder sb, Ctx c, String key, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<tr><th>").append(system(key, c)).append("</th><td>").append(esc(value)).append("</td></tr>");
    }

    private void gradeTable(StringBuilder sb, Block b, Ctx c) {
        sectionTitle(sb, b, c, "GRADES");
        if (c.d.items().isEmpty()) return;
        sb.append("<table class=\"grid\"><thead><tr><th>").append(system("ITEM", c)).append("</th><th class=\"val\">")
                .append(system("RESULT", c)).append("</th></tr></thead><tbody>");
        for (Row r : c.d.items()) {
            sb.append("<tr><td style=\"padding-").append(c.rtl ? "right" : "left").append(":").append(6 + r.depth() * 14).append("px;\">")
                    .append(bilingual(r.label(), "", c)).append("</td><td class=\"val\">").append(esc(r.value())).append("</td></tr>");
        }
        sb.append("</tbody></table>");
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
            sb.append("<td class=\"sig\"><div class=\"sig-space\"></div><div class=\"sig-line\"></div><div class=\"sig-title\">")
                    .append(bilingual(s.title(), "", c)).append("</div>");
            if (s.name() != null && !s.name().isBlank()) sb.append("<div class=\"sig-name\">").append(esc(s.name())).append("</div>");
            sb.append("</td>");
        }
        sb.append("</tr></table>");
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
        String primary = SYSTEM.getOrDefault(c.primary, SYSTEM.get("en")).getOrDefault(key, SYSTEM.get("en").getOrDefault(key, key));
        String second = c.secondary == null ? null : SYSTEM.getOrDefault(c.secondary, SYSTEM.get("en")).get(key);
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
                + ".sig-space{height:48px;}.sig-line{border-top:1px solid #111827;}.sig-title{font-weight:bold;margin-top:3px;}.sig-name{margin-top:2px;}"
                + ".footer{margin-top:18px;font-size:" + (base * 0.85) + "px;color:#9ca3af;text-align:" + end + ";}";
    }

    private record Ctx(LayoutDocument doc, ReportLayoutData d, String primary, String secondary, boolean inline, boolean rtl) {
        String fallback(String key) {
            return SYSTEM.getOrDefault(primary, SYSTEM.get("en")).getOrDefault(key, SYSTEM.get("en").getOrDefault(key, key));
        }
    }

    // ───────────────────────── chữ hệ thống ─────────────────────────

    /** Nhãn cố định của renderer (không thuộc dữ liệu trung tâm) theo ngôn ngữ; ngôn ngữ lạ → tiếng Anh. */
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
