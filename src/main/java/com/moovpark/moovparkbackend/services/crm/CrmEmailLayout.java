package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.Paragraph;
import org.commonmark.node.BulletList;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.NodeRenderer;
import org.commonmark.renderer.html.AttributeProvider;
import org.commonmark.renderer.html.HtmlNodeRendererContext;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.html.HtmlWriter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/**
 * Khung thư mang dấu ấn MoovPark ("Giáo dục thân thiện": màu và chữ lấy từ logo "Edutainment for all").
 *
 * <p>WHY hai khung: thư 1:1 của sales phải trông như người viết (không banner, không ảnh, ít link) để vào hộp Chính của
 * Gmail; bản tin chiến dịch thì cần header, hero, nút và chân thư có huỷ đăng ký. Khung do mã dựng bằng bảng HTML chuẩn
 * email (không dùng flex/grid, không web font) vì Gmail và Outlook bỏ qua những thứ đó.</p>
 *
 * <p>Nội dung do marketing viết bằng markdown nên được gắn style từng thẻ ở đây thay vì để khách thấy kiểu mặc định của
 * trình đọc thư. Danh sách đánh số của bản tin thành ô số 01/02/03 (không dùng ảnh icon: nhiều hộp thư tắt ảnh), và
 * blockquote thành khung nền màu: bắt đầu bằng {@code [event]} là khung sự kiện (nền cam nhạt), còn lại là khung mẹo
 * (nền cyan nhạt).</p>
 */
@Component
public class CrmEmailLayout {

    // Bảng màu lấy từ logo MoovPark. Chữ cam cỡ nhỏ dùng bản đậm hơn để đạt tương phản AA trên nền trắng.
    static final String NAVY = "#0b1f3a";
    static final String BLUE = "#074694";
    static final String CYAN = "#50cddf";
    static final String ORANGE = "#ff924e";
    static final String ORANGE_TEXT = "#c2410c";
    static final String PAGE_BG = "#eef9fb";
    static final String CYAN_SOFT = "#e8f8fb";
    static final String ORANGE_SOFT = "#fff3ea";
    static final String BODY = "#3c4b5c";
    static final String MUTED = "#5f6f80";
    private static final String FONT = "-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif";
    private static final String EVENT_MARKER = "[event]";

    private final String brandName;
    private final String logoUrl;
    private final String siteUrl;
    private final String privacyUrl;
    private final boolean signatureLogo;
    /** Chữ ký có dải màu và wordmark (true) hay chữ thuần (false, mặc định). */
    private final boolean brandedSignature;

    private final Parser parser = Parser.builder().build();
    private final HtmlRenderer letterRenderer = renderer(false);
    private final HtmlRenderer newsletterRenderer = renderer(true);

    public CrmEmailLayout(
            @Value("${app.crm.brand.name:MoovPark}") String brandName,
            @Value("${app.crm.brand.logo-url:https://www.moovpark.com/images/branding/moovpark-logo.png}") String logoUrl,
            @Value("${app.crm.brand.site-url:https://moovpark.com}") String siteUrl,
            @Value("${app.crm.brand.privacy-url:}") String privacyUrl,
            @Value("${app.crm.brand.signature-logo:false}") boolean signatureLogo,
            @Value("${app.crm.brand.signature-branded:false}") boolean brandedSignature) {
        this.brandName = brandName;
        this.logoUrl = logoUrl;
        this.siteUrl = siteUrl;
        this.privacyUrl = privacyUrl;
        this.signatureLogo = signatureLogo;
        this.brandedSignature = brandedSignature;
    }

    /** Dùng khi không có Spring (test đơn vị): cấu hình mặc định của MoovPark. */
    public static CrmEmailLayout withDefaults() {
        return new CrmEmailLayout("MoovPark", "https://www.moovpark.com/images/branding/moovpark-logo.png",
                "https://moovpark.com", "", false, false);
    }

    /** Các phần của một thư cần dựng. {@code bodyMarkdown} đã thay biến nhưng CHƯA render sang HTML. */
    public record Parts(String subject, String bodyHtml, String preheader, String heroImageUrl, String heroAlt,
                        String ctaLabel, String ctaUrl, String unsubscribeUrl, String senderIdentity, String senderName,
                        String locale) {}

    /** Markdown → HTML đã gắn style theo khung. Giá trị biến được thế vào SAU bước này (xem CrmTemplateRenderer). */
    public String body(String markdown, CrmTemplateLayout layout) {
        Node document = parser.parse(markdown == null ? "" : markdown);
        return (layout == CrmTemplateLayout.NEWSLETTER ? newsletterRenderer : letterRenderer).render(document);
    }

    /** Trọn tài liệu HTML của thư. */
    public String wrap(CrmTemplateLayout layout, Parts p) {
        return layout == CrmTemplateLayout.NEWSLETTER ? newsletter(p) : letter(p);
    }

    // ───────────────────────── LETTER ─────────────────────────

    private String letter(Parts p) {
        boolean vi = isVi(p.locale());
        StringBuilder sb = new StringBuilder();
        sb.append("<div style=\"margin:0;padding:0;font-family:").append(FONT).append(";font-size:16px;line-height:1.6;color:#1f2937\">")
                .append(p.bodyHtml());
        if (p.senderName() != null && !p.senderName().isBlank()) sb.append(signature(p.senderName().trim(), vi));
        if (p.unsubscribeUrl() != null) {
            sb.append("<p style=\"margin:24px 0 0;padding-top:12px;border-top:1px solid #e5e7eb;font-size:12px;line-height:1.6;color:")
                    .append(MUTED).append("\">")
                    .append(vi ? "Bạn nhận thư này vì đã để lại thông tin với MoovPark. " : "You are receiving this because you shared your details with MoovPark. ")
                    .append("<a href=\"").append(attr(p.unsubscribeUrl())).append("\" style=\"color:").append(MUTED).append("\">")
                    .append(vi ? "Huỷ đăng ký" : "Unsubscribe").append("</a>");
            if (notBlank(p.senderIdentity())) sb.append("<br>").append(EmailLayout.esc(p.senderIdentity().trim()));
            sb.append("</p>");
        }
        return sb.append("</div>").toString();
    }

    /** Chữ ký bằng chữ: dải 3 màu nhỏ, tên đậm, "Moov" xanh + "Park" cam đậm, website. Logo nhỏ chỉ khi bật trong cấu hình. */
    private String signature(String senderName, boolean vi) {
        if (!brandedSignature) return plainSignature(senderName);
        StringBuilder sb = new StringBuilder("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:20px 0 0\"><tr><td style=\"padding:0\">")
                .append(stripe(24, 3, 3)).append("</td></tr><tr><td style=\"padding:10px 0 0;font-family:").append(FONT)
                .append(";font-size:14px;line-height:1.6;color:").append(MUTED).append("\">")
                .append("<strong style=\"color:").append(NAVY).append("\">").append(EmailLayout.esc(senderName)).append("</strong><br>")
                .append(wordmark()).append(" · ").append("<a href=\"").append(attr(siteUrl)).append("\" style=\"color:").append(BLUE).append("\">")
                .append(EmailLayout.esc(siteUrl.replaceFirst("^https?://", ""))).append("</a>");
        if (signatureLogo) {
            sb.append("<br><img src=\"").append(attr(logoUrl)).append("\" alt=\"").append(attr(brandName))
                    .append("\" width=\"96\" style=\"display:block;border:0;height:auto;margin-top:8px\">");
        }
        return sb.append("</td></tr></table>").toString();
    }

    /**
     * Chữ ký chữ thuần mặc định: một đoạn văn, tên đậm, dòng thứ hai là tên thương hiệu và website dạng chữ thường.
     * WHY: bảng dải màu, wordmark nhiều màu và ảnh là dấu hiệu của thư marketing; thư 1-1 trông như thư người viết thì
     * Gmail dễ xếp vào hộp Chính hơn tab Quảng cáo.
     */
    private String plainSignature(String senderName) {
        return "<p style=\"margin:20px 0 0;font-family:" + FONT + ";font-size:14px;line-height:1.6;color:" + MUTED + "\">"
                + "<strong>" + EmailLayout.esc(senderName) + "</strong><br>"
                + EmailLayout.esc(brandName) + " · "
                + "<a href=\"" + attr(siteUrl) + "\" style=\"color:" + MUTED + "\">"
                + EmailLayout.esc(siteUrl.replaceFirst("^https?://", "")) + "</a></p>";
    }

    private static String wordmark() {
        return "<span style=\"font-weight:800;color:" + BLUE + "\">Moov</span><span style=\"font-weight:800;color:" + ORANGE_TEXT + "\">Park</span>";
    }

    // ───────────────────────── NEWSLETTER ─────────────────────────

    private String newsletter(Parts p) {
        boolean vi = isVi(p.locale());
        String lang = vi ? "vi" : "en";
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!DOCTYPE html>\n<html lang=\"").append(lang).append("\" dir=\"ltr\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<meta name=\"color-scheme\" content=\"light dark\"><meta name=\"supported-color-schemes\" content=\"light dark\">")
                .append("<title>").append(EmailLayout.esc(p.subject())).append("</title>")
                .append("<style>")
                // Chế độ tối: đổi nền và chữ qua class. Logo nằm trên ô trắng để chữ xanh của logo vẫn đọc được.
                .append("@media (prefers-color-scheme:dark){.mp-bg{background:#0b1220!important}.mp-card{background:#111a2b!important}")
                .append(".mp-t{color:#c9d4df!important}.mp-h{color:#ffffff!important}.mp-soft-c{background:#13324a!important}.mp-soft-o{background:#3a2414!important}")
                .append(".mp-logo{background:#ffffff!important}}")
                .append("[data-ogsc] .mp-bg{background:#0b1220!important}[data-ogsc] .mp-card{background:#111a2b!important}[data-ogsc] .mp-t{color:#c9d4df!important}")
                .append("@media (max-width:620px){.mp-pad{padding-left:20px!important;padding-right:20px!important}.mp-btn a{display:block!important;text-align:center!important}}")
                .append("</style></head>")
                .append("<body class=\"mp-bg\" style=\"margin:0;padding:0;background-color:").append(PAGE_BG).append("\">");
        if (notBlank(p.preheader())) {
            // Chữ xem trước ẩn, kèm ký tự đệm để hộp thư không kéo nội dung thư lên làm dòng xem trước.
            sb.append("<div style=\"display:none;max-height:0;overflow:hidden;opacity:0;font-size:1px;line-height:1px;color:").append(PAGE_BG)
                    .append("\">").append(EmailLayout.esc(p.preheader().trim())).append("&#847;&zwnj;&nbsp;".repeat(40)).append("</div>");
        }
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"mp-bg\" bgcolor=\"")
                .append(PAGE_BG).append("\"><tr><td align=\"center\" style=\"padding:24px 12px\">")
                .append("<table role=\"presentation\" width=\"600\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"mp-card\" bgcolor=\"#ffffff\" ")
                .append("style=\"width:100%;max-width:600px;background-color:#ffffff;border-radius:16px;overflow:hidden\">");

        // Header: logo + dải 3 màu (cyan / xanh / cam, tỷ lệ 50/30/20) dựng bằng ô màu đặc, không ảnh.
        sb.append("<tr><td class=\"mp-pad\" style=\"padding:28px 40px 20px\"><a href=\"").append(attr(siteUrl)).append("\">")
                .append("<span class=\"mp-logo\" style=\"display:inline-block;border-radius:8px\"><img src=\"").append(attr(logoUrl))
                .append("\" alt=\"").append(attr(brandName)).append("\" width=\"160\" style=\"display:block;border:0;height:auto;max-width:160px\"></span></a></td></tr>")
                .append("<tr><td>").append(stripe(0, 6, 0)).append("</td></tr>");

        if (heroOk(p.heroImageUrl())) {
            sb.append("<tr><td class=\"mp-pad\" style=\"padding:28px 40px 0\"><img src=\"").append(attr(p.heroImageUrl())).append("\" alt=\"")
                    .append(attr(p.heroAlt() == null ? "" : p.heroAlt())).append("\" width=\"520\" style=\"display:block;width:100%;max-width:520px;height:auto;border:0;border-radius:12px\"></td></tr>");
        }

        sb.append("<tr><td class=\"mp-pad mp-t\" style=\"padding:28px 40px 8px;font-family:").append(FONT)
                .append(";font-size:16px;line-height:26px;color:").append(BODY).append("\">").append(p.bodyHtml()).append("</td></tr>");

        if (notBlank(p.ctaLabel()) && heroOk(p.ctaUrl())) sb.append(button(p.ctaLabel().trim(), p.ctaUrl()));

        // Chân thư: dải xanh đậm, tên công ty, pháp nhân + địa chỉ, lý do nhận thư và huỷ đăng ký.
        sb.append("<tr><td style=\"padding:28px 0 0\"></td></tr><tr><td class=\"mp-pad\" bgcolor=\"").append(NAVY)
                .append("\" style=\"padding:24px 40px;background-color:").append(NAVY).append(";font-family:").append(FONT)
                .append(";font-size:12px;line-height:18px;color:#c9dcef\">")
                .append("<strong style=\"font-size:14px;color:#ffffff\">MoovPark</strong> · Edutainment for all");
        if (notBlank(p.senderIdentity())) sb.append("<br>").append(EmailLayout.esc(p.senderIdentity().trim()));
        if (p.unsubscribeUrl() != null) {
            sb.append("<br><br>").append(vi ? "Bạn nhận thư này vì trung tâm đã đăng ký nhận tin từ MoovPark. " : "You are receiving this because your center signed up for MoovPark updates. ")
                    .append("<a href=\"").append(attr(p.unsubscribeUrl())).append("\" style=\"color:#8fdcec;text-decoration:underline\">")
                    .append(vi ? "Huỷ đăng ký" : "Unsubscribe").append("</a>");
        }
        if (notBlank(privacyUrl)) {
            sb.append(" · <a href=\"").append(attr(privacyUrl)).append("\" style=\"color:#8fdcec;text-decoration:underline\">")
                    .append(vi ? "Chính sách bảo mật" : "Privacy policy").append("</a>");
        }
        return sb.append("</td></tr></table></td></tr></table></body></html>").toString();
    }

    /** Nút chính dạng "bulletproof": ô bảng có màu nền + VML cho Outlook Windows (không hiểu bo góc của thẻ a). */
    private String button(String label, String url) {
        String l = EmailLayout.esc(label);
        String u = attr(url);
        return "<tr><td class=\"mp-pad\" style=\"padding:8px 40px 0\"><table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"mp-btn\"><tr>"
                + "<td bgcolor=\"" + ORANGE + "\" style=\"border-radius:999px;background-color:" + ORANGE + "\">"
                + "<!--[if mso]><v:roundrect xmlns:v=\"urn:schemas-microsoft-com:vml\" xmlns:w=\"urn:schemas-microsoft-com:office:word\" href=\"" + u
                + "\" style=\"height:48px;v-text-anchor:middle;width:240px\" arcsize=\"50%\" stroke=\"f\" fillcolor=\"" + ORANGE
                + "\"><w:anchorlock/><center style=\"color:" + NAVY + ";font-family:Arial,sans-serif;font-size:16px;font-weight:bold\">" + l
                + "</center></v:roundrect><![endif]--><!--[if !mso]><!-->"
                + "<a href=\"" + u + "\" style=\"display:inline-block;padding:14px 32px;font-family:" + FONT + ";font-size:16px;font-weight:700;line-height:20px;color:"
                + NAVY + ";text-decoration:none;border-radius:999px;background-color:" + ORANGE + "\">" + l + "</a><!--<![endif]-->"
                + "</td></tr></table></td></tr>";
    }

    /** Dải 3 màu. {@code width} = 0 nghĩa là chiếm hết bề ngang (chia 50/30/20); khác 0 là ba ô vuông nhỏ cố định. */
    private static String stripe(int width, int height, int fixedCells) {
        String cell = "<td %s height=\"" + height + "\" bgcolor=\"%s\" style=\"height:" + height + "px;font-size:0;line-height:0;background-color:%s\">&nbsp;</td>";
        if (fixedCells > 0) {
            int each = width / fixedCells;
            String w = "width=\"" + each + "\"";
            return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                    + cell.formatted(w, CYAN, CYAN) + cell.formatted(w, BLUE, BLUE) + cell.formatted(w, ORANGE, ORANGE) + "</tr></table>";
        }
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                + cell.formatted("width=\"50%\"", CYAN, CYAN) + cell.formatted("width=\"30%\"", BLUE, BLUE)
                + cell.formatted("width=\"20%\"", ORANGE, ORANGE) + "</tr></table>";
    }

    // ───────────────────────── markdown → HTML có style ─────────────────────────

    private static HtmlRenderer renderer(boolean newsletter) {
        HtmlRenderer.Builder b = HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true)
                .attributeProviderFactory(ctx -> new Styles(newsletter));
        if (newsletter) {
            b.nodeRendererFactory(ctx -> new BoxRenderer(ctx));
        }
        return b.build();
    }

    /** Gắn style inline theo thẻ (hộp thư không đọc được CSS ngoài, và nhiều cái bỏ cả thẻ style). */
    private static final class Styles implements AttributeProvider {
        private final boolean newsletter;

        Styles(boolean newsletter) {
            this.newsletter = newsletter;
        }

        @Override
        public void setAttributes(Node node, String tagName, Map<String, String> attributes) {
            String heading = newsletter ? NAVY : "#111827";
            switch (tagName) {
                case "h1" -> style(attributes, "margin:0 0 12px;font-size:28px;line-height:36px;font-weight:800;color:" + heading, newsletter ? "mp-h" : null);
                case "h2" -> style(attributes, "margin:24px 0 8px;font-size:20px;line-height:28px;font-weight:700;color:" + heading, newsletter ? "mp-h" : null);
                case "h3" -> style(attributes, "margin:20px 0 6px;font-size:17px;line-height:24px;font-weight:700;color:" + heading, newsletter ? "mp-h" : null);
                case "p" -> {
                    if (!(node.getParent() instanceof ListItem)) style(attributes, "margin:0 0 16px", null);
                }
                case "a" -> style(attributes, "color:" + BLUE + ";text-decoration:underline", null);
                case "ul" -> style(attributes, "margin:0 0 16px;padding-left:22px", null);
                case "ol" -> style(attributes, "margin:0 0 16px;padding-left:22px", null);
                case "li" -> style(attributes, "margin:0 0 6px", null);
                case "img" -> style(attributes, "max-width:100%;height:auto;border:0" + (newsletter ? ";border-radius:12px" : ""), null);
                case "hr" -> style(attributes, "border:0;border-top:1px solid #dce4ec;margin:24px 0", null);
                case "blockquote" -> style(attributes, "margin:0 0 16px;padding:8px 16px;border-left:3px solid " + CYAN + ";color:" + MUTED, null);
                default -> { }
            }
        }

        private static void style(Map<String, String> attributes, String css, String cssClass) {
            attributes.put("style", css);
            if (cssClass != null) attributes.put("class", cssClass);
        }
    }

    /** Bản tin: blockquote thành khung màu, danh sách đánh số thành ô số 01/02/03. */
    private static final class BoxRenderer implements NodeRenderer {
        private final HtmlNodeRendererContext context;
        private final HtmlWriter html;

        BoxRenderer(HtmlNodeRendererContext context) {
            this.context = context;
            this.html = context.getWriter();
        }

        @Override
        public Set<Class<? extends Node>> getNodeTypes() {
            return Set.of(BlockQuote.class, OrderedList.class);
        }

        @Override
        public void render(Node node) {
            if (node instanceof BlockQuote quote) box(quote);
            else if (node instanceof OrderedList list) numbered(list);
        }

        private void box(BlockQuote quote) {
            boolean event = isEvent(quote);
            String soft = event ? ORANGE_SOFT : CYAN_SOFT;
            raw("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 20px\"><tr><td class=\"",
                    event ? "mp-soft-o" : "mp-soft-c", "\" bgcolor=\"", soft,
                    "\" style=\"padding:16px 20px;border-radius:12px;background-color:", soft,
                    ";font-size:15px;line-height:24px;color:", NAVY, "\">");
            renderChildren(quote);
            raw("</td></tr></table>");
        }

        private void numbered(OrderedList list) {
            int n = Math.max(1, list.getStartNumber());
            for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
                raw("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 14px\"><tr>",
                        "<td width=\"52\" valign=\"top\" style=\"padding:0 12px 0 0\"><table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>",
                        "<td width=\"40\" height=\"40\" align=\"center\" class=\"mp-soft-c\" bgcolor=\"", CYAN_SOFT,
                        "\" style=\"width:40px;height:40px;border-radius:12px;background-color:", CYAN_SOFT,
                        ";font-size:15px;font-weight:800;color:", BLUE, "\">", String.format("%02d", n++), "</td></tr></table></td>",
                        "<td valign=\"top\" style=\"font-size:16px;line-height:26px\">");
                renderChildren(item);
                raw("</td></tr></table>");
            }
        }

        /** {@code HtmlWriter.raw} trả về void nên không nối chuỗi được; gom nhiều mảnh vào một lời gọi. */
        private void raw(String... parts) {
            for (String part : parts) html.raw(part);
        }

        private void renderChildren(Node parent) {
            Node child = parent.getFirstChild();
            while (child != null) {
                Node next = child.getNext();
                context.render(child);
                child = next;
            }
        }

        /** Blockquote mở đầu bằng {@code [event]} là khung sự kiện; bỏ dấu hiệu đó khỏi chữ hiển thị. */
        private static boolean isEvent(BlockQuote quote) {
            boolean[] found = {false};
            quote.accept(new AbstractVisitor() {
                @Override
                public void visit(Text text) {
                    if (!found[0] && text.getLiteral().stripLeading().startsWith(EVENT_MARKER)) {
                        found[0] = true;
                        text.setLiteral(text.getLiteral().stripLeading().substring(EVENT_MARKER.length()).stripLeading());
                    }
                }

                @Override
                public void visit(Paragraph paragraph) {
                    // Chỉ xét đoạn đầu tiên của blockquote.
                    if (paragraph == quote.getFirstChild()) super.visit(paragraph);
                }

                @Override
                public void visit(Heading heading) { }

                @Override
                public void visit(Link link) { }

                @Override
                public void visit(Image image) { }

                @Override
                public void visit(ListItem listItem) { }

                @Override
                public void visit(BulletList bulletList) { }

                @Override
                public void visit(ThematicBreak thematicBreak) { }
            });
            return found[0];
        }
    }

    // ───────────────────────── tiện ích ─────────────────────────

    private static boolean isVi(String locale) {
        return locale == null || locale.isBlank() || locale.toLowerCase().startsWith("vi");
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    /** Ảnh và nút chỉ nhận https: không để mẫu thư trỏ tới javascript: hay http không mã hoá. */
    static boolean heroOk(String url) {
        return url != null && url.trim().toLowerCase().startsWith("https://");
    }

    private static String attr(String s) {
        return EmailLayout.esc(s == null ? "" : s.trim()).replace("\"", "&quot;");
    }
}
