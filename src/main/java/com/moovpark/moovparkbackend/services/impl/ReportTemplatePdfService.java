package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.ReportResponses.CriterionResponse;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.ReportTemplateDetail;
import com.moovpark.moovparkbackend.dto.response.ReportResponses.SectionResponse;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import com.moovpark.moovparkbackend.utils.StudentReportI18n;
import com.moovpark.moovparkbackend.utils.StudentReportI18n.Key;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Render Term Report template -> PDF (Phase 1: preview bản trống / form mẫu).
 *
 * <p>WHY OpenHTMLtoPDF: compose HTML/CSS server-side rồi xuất PDF, không cần
 * headless Chrome. Term report là layout dạng bảng tĩnh nên CSS đủ sức.</p>
 *
 * <p><b>Lưu ý XHTML:</b> OpenHTMLtoPDF parse bằng XML parser strict → HTML phải
 * well-formed (self-close thẻ rỗng, escape &amp; &lt; &gt;). Mọi text người dùng
 * đều đi qua {@link #esc}.</p>
 *
 * <p>Branding (orientation/pageSize/màu/logo) lấy từ template → tuỳ biến theo
 * trung tâm (white-label).</p>
 *
 * <p>Font Unicode + resolve ảnh nằm ở {@link PdfRenderSupport} — dùng chung với
 * certificate và báo cáo tháng.</p>
 */
@Service
@RequiredArgsConstructor
public class ReportTemplatePdfService {

    private final PdfRenderSupport pdf;

    public byte[] renderPreview(ReportTemplateDetail t) {
        return renderPreview(t, "en");
    }

    public byte[] renderPreview(ReportTemplateDetail t, String lang) {
        return pdf.toPdf(buildHtml(t, lang), "template preview", t.id());
    }

    /**
     * Render report ĐÃ ĐIỀN của 1 học viên (Phase 2). {@code template} có thể null
     * (report free-text legacy / template đã xoá) → fallback render flat results.
     */
    public byte[] renderReport(ReportDetail report, ReportTemplateDetail template) {
        return renderReport(report, template, "en");
    }

    public byte[] renderReport(ReportDetail report, ReportTemplateDetail template, String lang) {
        return pdf.toPdf(buildReportHtml(report, template, lang), "report", report.id());
    }

    // ──────────────────────── HTML builder ────────────────────────

    private String buildHtml(ReportTemplateDetail t, String lang) {
        String color = blankToDefault(t.primaryColor(), "#1d4ed8");

        StringBuilder sb = new StringBuilder(4096);
        openHtml(sb, color, t.orientation(), t.pageSize());

        // Header: brand banner + student meta (form trống, chưa có HV/level).
        appendHeader(sb, t, null, null, null, lang);

        // Mascot float phải → intro wrap bên trái (giống mẫu).
        appendIllustrations(sb, t);
        appendIntro(sb, t);
        appendPeriodBadge(sb, t.term());   // preview dùng term mặc định của template
        sb.append("<div style=\"clear:both;\"></div>");

        // Sections — 2 cột (giống PDF mẫu), form trống (values=null).
        sb.append(renderSectionsTwoColumn(t.sections(), null, lang));

        // Trainer notes block (trống)
        sb.append("<div class=\"notes-h\">")
          .append(esc(notBlank(t.trainerNotesLabel()) ? t.trainerNotesLabel() : tr(lang, Key.TRAINER_NOTES)))
          .append("</div><div class=\"notes-box\"></div>");

        appendBrandFooter(sb, t);
        sb.append("</body></html>");
        return sb.toString();
    }

    /** Report đã điền của 1 học viên. template==null → fallback flat results. */
    private String buildReportHtml(ReportDetail r, ReportTemplateDetail t, String lang) {
        String color = t != null ? blankToDefault(t.primaryColor(), "#1d4ed8") : "#1d4ed8";
        String orientation = t != null ? t.orientation() : "PORTRAIT";
        String pageSize = t != null ? t.pageSize() : "A4";

        StringBuilder sb = new StringBuilder(4096);
        openHtml(sb, color, orientation, pageSize);

        // Header: logo + brand banner + tên HV + level/class (đã điền).
        if (t != null) {
            appendHeader(sb, t, blankToDefault(r.studentName(), "—"), r.className(), r.level(), lang);
            appendIllustrations(sb, t);
            appendIntro(sb, t);
            // SESSION → ngày buổi; TERM → term của report (fallback term template).
            String badge = "SESSION".equalsIgnoreCase(r.periodType()) && r.sessionDate() != null
                    ? formatDate(r.sessionDate())
                    : (notBlank(r.term()) ? r.term() : t.term());
            appendPeriodBadge(sb, badge);
            sb.append("<div style=\"clear:both;\"></div>");
        } else {
            // Report free-text (không template): header tối giản.
            sb.append("<table class=\"hdr\"><tr><td class=\"hdr-left\">")
              .append("<div class=\"brand-banner\">").append(esc(tr(lang, Key.REPORT))).append("</div></td>")
              .append("<td class=\"meta\"><div>").append(esc(tr(lang, Key.NAME))).append(": <b>")
              .append(esc(blankToDefault(r.studentName(), "—"))).append("</b></div>");
            if (notBlank(r.className())) {
                sb.append("<div>").append(esc(tr(lang, Key.CLASS_NAME))).append(": <b>").append(esc(r.className())).append("</b></div>");
            }
            sb.append("</td></tr></table>");
        }

        // Build map criterionId -> value từ results.
        Map<Integer, String> values = new HashMap<>();
        List<ReportDetailInfo> results = Optional.ofNullable(r.results()).orElseGet(List::of);
        for (ReportDetailInfo info : results) {
            if (info.getCriterionId() != null) values.put(info.getCriterionId(), info.getValue());
        }

        if (t != null && t.sections() != null && !t.sections().isEmpty()) {
            sb.append(renderSectionsTwoColumn(t.sections(), values, lang));
        } else {
            sb.append(renderFlatResults(results, lang));
        }

        // Trainer notes = comment.
        String notesLabel = (t != null && notBlank(t.trainerNotesLabel())) ? t.trainerNotesLabel() : tr(lang, Key.TRAINER_NOTES);
        sb.append("<div class=\"notes-h\">").append(esc(notesLabel)).append("</div>");
        sb.append("<div class=\"notes-box filled\">").append(esc(blankToDefault(r.comment(), ""))).append("</div>");

        if (t != null) appendBrandFooter(sb, t);
        sb.append("</body></html>");
        return sb.toString();
    }

    // ──────────────────────── shared fragments ────────────────────────

    private void openHtml(StringBuilder sb, String color, String orientation, String pageSize) {
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/>");
        sb.append("<style>").append(styleCss(color, orientation, pageSize)).append("</style></head><body>");
    }

    /**
     * Ảnh minh hoạ (mascot) — khối float:right để intro/title wrap bên trái,
     * bám theo layout mẫu. Tối đa 2 ảnh; bỏ qua nếu không có.
     */
    private void appendIllustrations(StringBuilder sb, ReportTemplateDetail t) {
        String i1 = pdf.resolveImageSrc(t.illustration1Url());
        String i2 = pdf.resolveImageSrc(t.illustration2Url());
        if (i1 == null && i2 == null) return;
        sb.append("<div class=\"illus\">");
        if (i1 != null) sb.append("<img class=\"illus-img\" src=\"").append(esc(i1)).append("\" />");
        if (i2 != null) sb.append("<img class=\"illus-img\" src=\"").append(esc(i2)).append("\" />");
        sb.append("</div>");
    }

    private void appendIntro(StringBuilder sb, ReportTemplateDetail t) {
        sb.append("<div class=\"title\">").append(esc(blankToDefault(t.title(), "TERM REPORT"))).append("</div>");
        if (notBlank(t.introText())) {
            sb.append("<div class=\"intro\">").append(esc(t.introText())).append("</div>");
        }
        if (notBlank(t.levelIntroText())) {
            sb.append("<div class=\"intro\">").append(esc(t.levelIntroText())).append("</div>");
        }
        // Badge kỳ/buổi render riêng (appendPeriodBadge) vì report có thể override.
    }

    /** Badge kỳ học / ngày buổi (nền màu chủ đạo). Bỏ qua nếu trống. */
    private void appendPeriodBadge(StringBuilder sb, String text) {
        if (notBlank(text)) {
            sb.append("<div class=\"term\">").append(esc(text)).append("</div>");
        }
    }

    private String formatDate(LocalDate d) {
        return d == null ? "" : d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    /**
     * Header: brand banner (headerText, fallback title) bên trái + meta (NAME/LEVEL
     * /CLASS) bên phải. {@code studentName}=null → form trống (gạch dưới).
     *
     * <p>{@code .hdr-left} khoá {@code flex-shrink:0} để cột phải (NAME có underline
     * dài) không bóp hẹp banner gây wrap.</p>
     */
    private void appendHeader(StringBuilder sb, ReportTemplateDetail t, String studentName, String className, String level, String lang) {
        // Header chỉ còn banner tên chương trình (đã bỏ logo header đầu trang).
        String banner = notBlank(t.headerText()) ? t.headerText() : blankToDefault(t.title(), tr(lang, Key.REPORT));
        boolean form = studentName == null;  // preview = form trống (chưa có HV).
        sb.append("<table class=\"hdr\"><tr>");
        sb.append("<td class=\"hdr-left\"><div class=\"brand-banner\">").append(esc(banner)).append("</div></td>");
        // NAME / LEVEL / CLASS nằm NGANG trên 1 dòng (canh phải, sát line).
        sb.append("<td class=\"meta\">");
        sb.append("<span class=\"mi\">").append(esc(tr(lang, Key.NAME))).append(": <b>")
          .append(form ? "<span class=\"nblank\"></span>" : esc(studentName))
          .append("</b></span>");
        // LEVEL nhập theo report (không còn ở template): form → gạch trống; report → giá trị.
        if (form) {
            sb.append("<span class=\"mi\">").append(esc(tr(lang, Key.LEVEL))).append(": <b><span class=\"nblank short\"></span></b></span>");
        } else if (notBlank(level)) {
            sb.append("<span class=\"mi\">").append(esc(tr(lang, Key.LEVEL))).append(": <b>").append(esc(level)).append("</b></span>");
        }
        if (notBlank(className)) {
            sb.append("<span class=\"mi\">").append(esc(tr(lang, Key.CLASS_NAME))).append(": <b>").append(esc(className)).append("</b></span>");
        }
        sb.append("</td></tr></table>");
    }

    /**
     * Footer: cột trái = footerText (vd địa chỉ "LAND OF CHAMPIONS...") + social
     * (website/facebook/instagram); cột phải = footer logo (vd Kids Moov).
     *
     * <p>WHY table thay flex: OpenHTMLtoPDF render table ổn định hơn flex cho
     * layout 2 cột canh giữa theo chiều dọc.</p>
     */
    private void appendBrandFooter(StringBuilder sb, ReportTemplateDetail t) {
        boolean hasText = notBlank(t.footerText());
        boolean hasSocial = notBlank(t.websiteUrl()) || notBlank(t.facebookUrl()) || notBlank(t.instagramUrl());
        String footerLogo = pdf.resolveImageSrc(t.footerLogoUrl());
        if (!hasText && !hasSocial && footerLogo == null) return;

        sb.append("<table class=\"footer\"><tr><td class=\"footer-info\">");
        if (hasText) {
            sb.append("<div class=\"footer-text\">").append(esc(t.footerText())).append("</div>");
        }
        if (hasSocial) {
            sb.append("<div class=\"socials\">");
            // Chip icon màu thương hiệu (OpenHTMLtoPDF không render icon font/SVG).
            appendSocial(sb, "WEB", "#0ea5e9", t.websiteUrl());
            appendSocial(sb, "f", "#1877f2", t.facebookUrl());
            appendSocial(sb, "IG", "#e4405f", t.instagramUrl());
            sb.append("</div>");
        }
        sb.append("</td>");
        if (footerLogo != null) {
            sb.append("<td class=\"footer-logo-cell\"><img class=\"footer-logo\" src=\"")
              .append(esc(footerLogo)).append("\" /></td>");
        }
        sb.append("</tr></table>");
    }

    /** 1 mục social: chip icon (nhãn ngắn trên nền màu thương hiệu) + handle/URL. */
    private void appendSocial(StringBuilder sb, String label, String bg, String value) {
        if (!notBlank(value)) return;
        sb.append("<span class=\"social\"><span class=\"ic\" style=\"background:").append(bg).append(";\">")
          .append(esc(label)).append("</span>").append(esc(value)).append("</span>");
    }

    /**
     * Sections vào bảng 2 cột. {@code values}=null → form trống; else điền giá trị
     * theo criterionId.
     */
    private String renderSectionsTwoColumn(List<SectionResponse> sections, Map<Integer, String> values, String lang) {
        if (sections == null || sections.isEmpty()) {
            return "<div class=\"intro\">" + esc(tr(lang, Key.NO_SECTIONS)) + "</div>";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<table class=\"grid\"><tr><td>");
        for (int i = 0; i < sections.size(); i++) {
            if (i > 0 && i % 2 == 0) sb.append("</td></tr><tr><td>");
            else if (i % 2 == 1) sb.append("</td><td>");
            sb.append(renderSection(sections.get(i), values));
        }
        if (sections.size() % 2 == 1) sb.append("</td><td></td></tr>");
        else sb.append("</td></tr>");
        sb.append("</table>");
        return sb.toString();
    }

    private String renderSection(SectionResponse s, Map<Integer, String> values) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"sec-h\">").append(esc(s.heading())).append("</div>");
        for (CriterionResponse c : s.criteria()) {
            sb.append(renderCriterion(c, values == null ? null : values.get(c.id())));
        }
        return sb.toString();
    }

    /** 1 dòng tiêu chí — hiển thị theo ratingType + giá trị (value=null → trống). */
    private String renderCriterion(CriterionResponse c, String value) {
        String label = esc(c.label());
        String type = c.ratingType() == null ? "CHECK" : c.ratingType().toUpperCase();
        // Form trống (value chưa truyền): ô vuông rỗng.
        if (value == null) {
            return "<div class=\"crit\"><span class=\"box\"></span>" + label + "</div>";
        }
        return switch (type) {
            case "TEXT" -> "<div class=\"crit\">" + label + ": <span class=\"val\">" + esc(value) + "</span></div>";
            case "STARS", "SCALE_1_5" ->
                    "<div class=\"crit\"><span class=\"box\"></span>" + label
                            + " <span class=\"val\">" + esc(value) + "/5</span></div>";
            default -> { // CHECK
                boolean on = isTruthy(value);
                String box = on ? "<span class=\"box checked\">✓</span>" : "<span class=\"box\"></span>";
                yield "<div class=\"crit\">" + box + label + "</div>";
            }
        };
    }

    /** Fallback khi không có template structure: liệt kê label/value phẳng. */
    private String renderFlatResults(List<ReportDetailInfo> results, String lang) {
        if (results == null || results.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"sec-h\">").append(esc(tr(lang, Key.RESULTS))).append("</div>");
        for (ReportDetailInfo info : results) {
            String label = info.getLabel() != null ? info.getLabel()
                    : (info.getTemplateTitle() != null ? info.getTemplateTitle() : "—");
            sb.append("<div class=\"crit\">").append(esc(label))
              .append(": <span class=\"val\">").append(esc(info.getValue())).append("</span></div>");
        }
        return sb.toString();
    }

    private boolean isTruthy(String v) {
        if (v == null) return false;
        String s = v.trim().toLowerCase();
        return s.equals("1") || s.equals("true") || s.equals("yes") || s.equals("y") || s.equals("✓");
    }

    // ──────────────────────── helpers ────────────────────────

    /** CSS dùng chung cho preview + report (chỉ khác data). */
    private String styleCss(String color, String orientation, String pageSize) {
        return pageRule(orientation, pageSize)
                + "body{font-family:'DejaVu Sans',Arial,sans-serif;color:#1f2937;font-size:11px;margin:0;}"
                + ".hdr{width:100%;border-collapse:collapse;border-bottom:3px solid" + color + ";margin-bottom:6px;}"
                + ".hdr td{vertical-align:bottom;padding-bottom:6px;}"
                + ".hdr-left{white-space:nowrap;}"
                + ".brand-banner{display:inline-block;white-space:nowrap;background:" + color + ";color:#fff;font-size:18px;font-weight:bold;letter-spacing:1px;padding:6px 14px;border-radius:5px;}"
                + ".meta{text-align:right;font-size:11px;line-height:1.6;}"
                + ".mi{margin-left:18px;white-space:nowrap;}"
                + ".nblank{display:inline-block;width:120px;border-bottom:1px solid #374151;}"
                + ".nblank.short{width:70px;}"
                + ".meta b{color:#111827;}"
                + ".title{display:inline-block;white-space:nowrap;background:#dc2626;color:#fff;font-size:13px;font-weight:bold;letter-spacing:1px;padding:4px 12px;margin:0 0 8px 0;border-radius:5px;}"
                + ".illus{float:right;width:38%;text-align:right;margin:0 0 6px 12px;}"
                + ".illus-img{max-height:95px;max-width:47%;margin-left:6px;vertical-align:top;}"
                + ".intro{font-size:10.5px;color:#4b5563;line-height:1.5;margin-bottom:4px;}"
                + ".term{display:inline-block;background:" + color + ";color:#fff;font-weight:bold;padding:3px 12px;border-radius:4px;margin:8px 0;}"
                + ".grid{width:100%;border-collapse:collapse;}"
                + ".grid td{vertical-align:top;width:50%;padding:0 8px 10px 0;}"
                + ".sec-h{font-weight:bold;color:" + color + ";border-bottom:1px solid #e5e7eb;padding-bottom:2px;margin-bottom:4px;font-size:11px;}"
                + ".crit{line-height:1.7;}"
                + ".box{display:inline-block;width:9px;height:9px;border:1px solid #9ca3af;margin-right:6px;text-align:center;line-height:9px;font-size:8px;}"
                + ".box.checked{background:" + color + ";color:#fff;border-color:" + color + ";}"
                + ".val{font-weight:bold;color:" + color + ";}"
                + ".notes-h{font-weight:bold;color:" + color + ";margin:14px 0 4px;}"
                + ".notes-box{border:1px solid #e5e7eb;min-height:60px;border-radius:4px;}"
                + ".notes-box.filled{padding:8px;font-size:10.5px;line-height:1.5;white-space:pre-wrap;}"
                + ".footer{width:100%;border-collapse:collapse;margin-top:16px;border-top:1px solid #e5e7eb;}"
                + ".footer td{vertical-align:middle;padding-top:8px;}"
                + ".footer-info{font-size:9px;color:#6b7280;line-height:1.6;}"
                + ".footer-text{font-weight:bold;color:#374151;font-size:9.5px;margin-bottom:2px;}"
                + ".socials{font-size:9px;color:#6b7280;}"
                + ".social{display:block;white-space:nowrap;margin-bottom:3px;}"
                + ".ic{display:inline-block;padding:1px 5px;color:#fff;font-weight:bold;font-size:8px;border-radius:3px;margin-right:4px;}"
                + ".footer-logo-cell{text-align:right;width:150px;vertical-align:middle;}"
                + ".footer-logo{max-height:66px;}";
    }

    /** @page CSS: size theo orientation + pageSize. */
    private String pageRule(String orientation, String pageSize) {
        String size = "LETTER".equalsIgnoreCase(pageSize) ? "letter" : "A4";
        String orient = "LANDSCAPE".equalsIgnoreCase(orientation) ? "landscape" : "portrait";
        return "@page{size:" + size + " " + orient + ";margin:1.4cm;}";
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private String blankToDefault(String s, String def) {
        return notBlank(s) ? s : def;
    }

    /** Escape cho XHTML well-formed. */
    private String esc(String s) {
        return PdfRenderSupport.esc(s);
    }

    private static String tr(String lang, Key key) {
        return StudentReportI18n.t(lang, key);
    }
}
