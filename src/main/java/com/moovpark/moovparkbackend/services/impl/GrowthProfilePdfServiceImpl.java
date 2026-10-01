package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillPoint;
import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.SkillSeries;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentRoadmapStep;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ReportTemplate;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ReportTemplateRepository;
import com.moovpark.moovparkbackend.services.GrowthProfilePdfService;
import com.moovpark.moovparkbackend.services.PdfRenderSupport;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class GrowthProfilePdfServiceImpl implements GrowthProfilePdfService {

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PdfRenderSupport pdf;
    private final ReportTemplateRepository templateRepository;
    private final PartnerRepository partnerRepository;

    @Override
    public byte[] render(ParentGrowthProfile profile, Integer rootTenantId, Integer branchId) {
        Partner root = partnerRepository.findById(rootTenantId).orElse(null);
        ReportTemplate template = templateRepository.findInScopeByStatus(rootTenantId, branchId, "PUBLISHED").stream()
                .sorted(Comparator.comparing((ReportTemplate item) -> branchId != null
                                && branchId.equals(item.getBranchId()) ? 0 : 1)
                        .thenComparing(ReportTemplate::getUpdatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                .findFirst().orElse(null);
        Brand brand = Brand.from(template, root, pdf);
        return pdf.toPdf(html(profile, brand), "growth profile", profile.id());
    }

    private String html(ParentGrowthProfile profile, Brand brand) {
        Labels label = Labels.forLang(profile.lang());
        StringBuilder out = new StringBuilder(12_000);
        out.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                .append("<html xmlns=\"http://www.w3.org/1999/xhtml\"><head><meta charset=\"UTF-8\"/>")
                .append("<style>").append(css(brand)).append("</style></head><body>");
        out.append("<table class=\"header\"><tr><td>");
        if (brand.logo() != null) out.append("<img class=\"logo\" src=\"").append(esc(brand.logo())).append("\" />");
        out.append("<div class=\"brand\">").append(esc(brand.header())).append("</div></td><td class=\"meta\">")
                .append("<b>").append(esc(profile.studentName())).append("</b><br/>")
                .append(esc(label.approved())).append(": ")
                .append(profile.approvedAt() == null ? "-" : profile.approvedAt().toLocalDate().format(DATE))
                .append("</td></tr></table>");
        out.append("<h1>").append(esc(label.title())).append("</h1>");
        section(out, label.overview(), "<p>" + esc(profile.overview()) + "</p>");
        appendProgress(out, profile.skillSeries(), label);
        if (!profile.skillInsights().isEmpty()) {
            StringBuilder body = new StringBuilder("<ul>");
            profile.skillInsights().forEach(item -> body.append("<li><b>").append(esc(item.getSkill()))
                    .append("</b> · ").append(esc(item.getNarrative())).append("</li>"));
            section(out, label.insights(), body.append("</ul>").toString());
        }
        section(out, label.learning(), bullets(profile.learningStyle()));

        out.append("<h2>").append(esc(label.roadmap())).append("</h2>");
        for (ParentRoadmapStep step : profile.roadmap()) {
            out.append("<div class=\"roadmap\"><div class=\"horizon\">").append(esc(step.horizon()))
                    .append("</div><h3>").append(esc(step.goal())).append("</h3>")
                    .append("<table class=\"activities\"><tr><th>").append(esc(label.inClass()))
                    .append("</th><th>").append(esc(label.atHome())).append("</th></tr><tr><td>")
                    .append(bullets(step.inClass())).append("</td><td>").append(bullets(step.atHome()))
                    .append("</td></tr></table>");
            if (step.suggestedCourse() != null) {
                out.append("<div class=\"course\"><b>").append(esc(label.course())).append(":</b> ")
                        .append(esc(step.suggestedCourse().title()));
                if (step.suggestedCourse().level() != null && !step.suggestedCourse().level().isBlank()) {
                    out.append(" · ").append(esc(step.suggestedCourse().level()));
                }
                out.append("</div>");
            }
            out.append("</div>");
        }
        section(out, label.tips(), bullets(profile.parentTips()));
        out.append("<div class=\"notice\">").append(esc(label.notice())).append("</div>");
        if (brand.footer() != null || brand.footerLogo() != null) {
            out.append("<table class=\"footer\"><tr><td>").append(esc(brand.footer()))
                    .append("</td><td class=\"footer-logo-cell\">");
            if (brand.footerLogo() != null) out.append("<img class=\"footer-logo\" src=\"")
                    .append(esc(brand.footerLogo())).append("\" />");
            out.append("</td></tr></table>");
        }
        return out.append("</body></html>").toString();
    }

    private static void appendProgress(StringBuilder out, List<SkillSeries> series, Labels label) {
        if (series == null || series.isEmpty()) return;
        StringBuilder body = new StringBuilder("<table class=\"progress\"><tr><th>")
                .append(esc(label.skill())).append("</th><th>").append(esc(label.trend()))
                .append("</th><th>").append(esc(label.latest())).append("</th></tr>");
        for (SkillSeries skill : series) {
            SkillPoint last = skill.points() == null || skill.points().isEmpty()
                    ? null : skill.points().get(skill.points().size() - 1);
            body.append("<tr><td>").append(esc(skill.skillName())).append("</td><td>")
                    .append(esc(skill.trend())).append("</td><td>")
                    .append(last == null ? "-" : String.format(Locale.ROOT, "%.1f / 100", last.score()))
                    .append("</td></tr>");
        }
        section(out, label.progress(), body.append("</table>").toString());
    }

    private static void section(StringBuilder out, String title, String body) {
        out.append("<h2>").append(esc(title)).append("</h2><div class=\"section\">")
                .append(body).append("</div>");
    }

    private static String bullets(List<String> items) {
        StringBuilder out = new StringBuilder("<ul>");
        if (items != null) items.forEach(item -> out.append("<li>").append(esc(item)).append("</li>"));
        return out.append("</ul>").toString();
    }

    private static String css(Brand brand) {
        return "@page{size:" + brand.pageSize() + " " + brand.orientation().toLowerCase(Locale.ROOT)
                + ";margin:15mm}body{font-family:'DejaVu Sans';font-size:10pt;color:#243142;line-height:1.5}"
                + ".header,.activities,.progress,.footer{width:100%;border-collapse:collapse}.header{border-bottom:3px solid "
                + brand.color() + ";margin-bottom:14px}.brand{font-size:14pt;font-weight:700;color:" + brand.color()
                + ";padding:5px 0}.logo{max-width:100px;max-height:44px}.meta{text-align:right;color:#667085}"
                + "h1{font-size:22pt;color:" + brand.color() + ";margin:12px 0}h2{font-size:13pt;color:"
                + brand.color() + ";margin:16px 0 7px;border-bottom:1px solid #d7deea;padding-bottom:4px}"
                + "h3{font-size:11pt;margin:4px 0 8px}.section{page-break-inside:avoid}.section p{white-space:pre-wrap}"
                + "ul{margin:4px 0;padding-left:18px}li{margin:3px 0}.roadmap{page-break-inside:avoid;border:1px solid #d7deea;"
                + "border-left:4px solid " + brand.color() + ";padding:10px;margin:8px 0;border-radius:4px}"
                + ".horizon{font-size:9pt;font-weight:700;color:" + brand.color() + ";text-transform:uppercase}"
                + ".activities th,.activities td,.progress th,.progress td{border:1px solid #d7deea;padding:6px;vertical-align:top}"
                + ".activities th,.progress th{background:#f3f6fa;text-align:left}.course{margin-top:7px;padding:6px;background:#f0f7ff}"
                + ".notice{margin-top:16px;padding:8px;background:#fff8e6;border:1px solid #f5d987;font-size:8.5pt}"
                + ".footer{margin-top:18px;border-top:1px solid #d7deea;font-size:8pt;color:#667085}.footer td{padding-top:8px}"
                + ".footer-logo-cell{text-align:right}.footer-logo{max-width:90px;max-height:36px}";
    }

    private static String esc(String value) { return PdfRenderSupport.esc(value); }

    private record Brand(String color, String header, String footer, String logo, String footerLogo,
                         String orientation, String pageSize) {
        static Brand from(ReportTemplate template, Partner root, PdfRenderSupport pdf) {
            String color = template != null && template.getPrimaryColor() != null
                    && COLOR.matcher(template.getPrimaryColor()).matches() ? template.getPrimaryColor() : "#1d4ed8";
            String rootName = root == null ? "MoovPark" : root.getName();
            String header = template != null && template.getHeaderText() != null
                    && !template.getHeaderText().isBlank() ? template.getHeaderText() : rootName;
            String footer = template != null && template.getFooterText() != null
                    && !template.getFooterText().isBlank() ? template.getFooterText() : rootName;
            String logo = pdf.resolveImageSrc(template != null ? template.getLogoUrl()
                    : root == null ? null : root.getAvatarUrl());
            String footerLogo = pdf.resolveImageSrc(template == null ? null : template.getFooterLogoUrl());
            String orientation = template != null && "LANDSCAPE".equalsIgnoreCase(template.getOrientation())
                    ? "LANDSCAPE" : "PORTRAIT";
            String pageSize = template != null && "LETTER".equalsIgnoreCase(template.getPageSize()) ? "LETTER" : "A4";
            return new Brand(color, header, footer, logo, footerLogo, orientation, pageSize);
        }
    }

    private record Labels(String title, String approved, String overview, String progress, String skill,
                          String trend, String latest, String insights, String learning, String roadmap,
                          String inClass, String atHome, String course, String tips, String notice) {
        static Labels forLang(String lang) {
            if (lang != null && lang.toLowerCase(Locale.ROOT).startsWith("vi")) {
                return new Labels("Hồ sơ phát triển học viên", "Duyệt ngày", "Tổng quan", "Tiến bộ theo kỹ năng",
                        "Kỹ năng", "Xu hướng", "Gần nhất", "Nhận định kỹ năng", "Phong cách học quan sát được",
                        "Lộ trình phát triển", "Tại lớp", "Tại nhà", "Khóa học gợi ý", "Gợi ý cho gia đình",
                        "Hồ sơ này hỗ trợ trao đổi giáo dục, không phải đánh giá hay chẩn đoán y khoa/tâm lý.");
            }
            return new Labels("Student Growth Profile", "Approved", "Overview", "Skill progress", "Skill",
                    "Trend", "Latest", "Skill insights", "Observed learning style", "Development roadmap",
                    "In class", "At home", "Suggested course", "Tips for family",
                    "This profile supports educational conversations; it is not a medical or psychological assessment or diagnosis.");
        }
    }
}
