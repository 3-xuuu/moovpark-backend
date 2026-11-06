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
    static final String BODY = "#3c4b5c";
    static final String MUTED = "#5f6f80";
    private static final String EVENT_MARKER = "[event]";

    /** Thương hiệu mặc định theo cấu hình yml; brand kit trong DB ghi đè từng trường lên bản này. */
    private final CrmBrand defaultBrand;
    private final boolean signatureLogo;

    private final Parser parser = Parser.builder().build();
    private final HtmlRenderer letterRenderer;
    private final HtmlRenderer newsletterRenderer;

    public CrmEmailLayout(
            @Value("${app.crm.brand.name:MoovPark}") String brandName,
            @Value("${app.crm.brand.logo-url:https://www.moovpark.com/images/branding/moovpark-logo.png}") String logoUrl,
            @Value("${app.crm.brand.site-url:https://moovpark.com}") String siteUrl,
            @Value("${app.crm.brand.privacy-url:}") String privacyUrl,
            @Value("${app.crm.brand.signature-logo:true}") boolean signatureLogo,
            @Value("${app.crm.brand.signature-branded:false}") boolean brandedSignature) {
        this.signatureLogo = signatureLogo;
        this.defaultBrand = new CrmBrand(brandName, logoUrl, null, 160, BLUE, CYAN, ORANGE, BODY, PAGE_BG, NAVY, "SYSTEM",
                brandName, "Edutainment for all", null, siteUrl, privacyUrl, Map.of(), null,
                brandedSignature ? CrmBrand.SIGNATURE_BRANDED : CrmBrand.SIGNATURE_PLAIN);
        this.letterRenderer = renderer(false, defaultBrand);
        this.newsletterRenderer = renderer(true, defaultBrand);
    }

    /** Thương hiệu mặc định (yml), nền để ghép brand kit lên. */
    public CrmBrand defaultBrand() {
        return defaultBrand;
    }

    /** Dùng khi không có Spring (test đơn vị): cấu hình mặc định của MoovPark. */
    public static CrmEmailLayout withDefaults() {
        return new CrmEmailLayout("MoovPark", "https://www.moovpark.com/images/branding/moovpark-logo.png",
                "https://moovpark.com", "", false, false);
    }

    /** Các phần của một thư cần dựng. {@code bodyMarkdown} đã thay biến nhưng CHƯA render sang HTML. */
    public record Parts(String subject, String bodyHtml, String preheader, String heroImageUrl, String heroAlt,
                        String ctaLabel, String ctaUrl, String unsubscribeUrl, String senderIdentity, String senderName,
                        String locale, CrmBrand brand, Signer signer) {

        public Parts(String subject, String bodyHtml, String preheader, String heroImageUrl, String heroAlt,
                     String ctaLabel, String ctaUrl, String unsubscribeUrl, String senderIdentity, String senderName,
                     String locale, CrmBrand brand) {
            this(subject, bodyHtml, preheader, heroImageUrl, heroAlt, ctaLabel, ctaUrl, unsubscribeUrl, senderIdentity,
                    senderName, locale, brand, null);
        }
    }

    /**
     * Chữ ký của sales (Cài đặt cá nhân). Logo, tên công ty và website KHÔNG nằm ở đây mà lấy từ brand kit, để sales không
     * đổi được phần thương hiệu. {@code legacyText} là ô chữ ký tự do kiểu cũ, chỉ có khi người đó chưa điền ô mới nào.
     */
    public record Signer(String name, String title, String phone, String zalo, String note, String legacyText) {
        public boolean hasName() {
            return name != null && !name.isBlank();
        }
    }

    /** Markdown → HTML đã gắn style theo khung. Giá trị biến được thế vào SAU bước này (xem CrmTemplateRenderer). */
    public String body(String markdown, CrmTemplateLayout layout) {
        return body(markdown, layout, null);
    }

    /** Như trên nhưng tô màu theo brand của thư (màu link, tiêu đề, khung mẹo). {@code brand} null = mặc định. */
    public String body(String markdown, CrmTemplateLayout layout, CrmBrand brand) {
        Node document = parser.parse(markdown == null ? "" : markdown);
        boolean news = layout == CrmTemplateLayout.NEWSLETTER;
        HtmlRenderer r = brand == null || brand.equals(defaultBrand) ? (news ? newsletterRenderer : letterRenderer) : rendererFor(news, brand);
        return r.render(document);
    }

    /** Số bộ renderer giữ lại cho brand khác mặc định; đủ cho mọi nước, và chặn tăng vô hạn do xem trước brand chưa lưu. */
    private static final int RENDERER_CACHE_MAX = 64;

    private final Map<String, HtmlRenderer> rendererCache = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, HtmlRenderer> eldest) {
                    return size() > RENDERER_CACHE_MAX;
                }
            });

    /** Dựng renderer markdown một lần cho mỗi (khung, brand): mỗi người nhận của chiến dịch đi qua đây. */
    private HtmlRenderer rendererFor(boolean newsletter, CrmBrand brand) {
        // CrmBrand là record nên toString() liệt kê mọi trường: dùng làm khoá ổn định, và không có trường nào là bí mật.
        return rendererCache.computeIfAbsent((newsletter ? "N|" : "L|") + brand, k -> renderer(newsletter, brand));
    }

    private CrmBrand brandOf(Parts p) {
        return p.brand() == null ? defaultBrand : p.brand();
    }

    /** Trọn tài liệu HTML của thư. */
    public String wrap(CrmTemplateLayout layout, Parts p) {
        return layout == CrmTemplateLayout.NEWSLETTER ? newsletter(p) : letter(p);
    }

    // ───────────────────────── LETTER ─────────────────────────

    private String letter(Parts p) {
        CrmBrand b = brandOf(p);
        boolean vi = isVi(p.locale());
        StringBuilder sb = new StringBuilder();
        sb.append("<div style=\"margin:0;padding:0;font-family:").append(b.fontStack()).append(";font-size:16px;line-height:1.6;color:#1f2937\">")
                .append(p.bodyHtml());
        if (p.signer() != null && p.signer().hasName()) sb.append(signerBlock(b, p.signer()));
        else if (p.senderName() != null && !p.senderName().isBlank()) sb.append(signature(b, p.senderName().trim()));
        if (p.unsubscribeUrl() != null) {
            sb.append("<p style=\"margin:24px 0 0;padding-top:12px;border-top:1px solid #e5e7eb;font-size:12px;line-height:1.6;color:")
                    .append(MUTED).append("\">")
                    .append(vi ? "Bạn nhận thư này vì đã để lại thông tin với " : "You are receiving this because you shared your details with ")
                    .append(EmailLayout.esc(b.name())).append(". ")
                    .append("<a href=\"").append(attr(p.unsubscribeUrl())).append("\" style=\"color:").append(MUTED).append("\">")
                    .append(vi ? "Huỷ đăng ký" : "Unsubscribe").append("</a>");
            if (notBlank(p.senderIdentity())) sb.append("<br>").append(EmailLayout.esc(p.senderIdentity().trim()));
            sb.append("</p>");
        }
        return sb.append("</div>").toString();
    }

    /** Chữ ký: mặc định chữ thuần; kiểu BRANDED có dải màu và tên thương hiệu in màu. Logo nhỏ chỉ khi bật trong cấu hình. */
    private String signature(CrmBrand b, String senderName) {
        if (!b.brandedSignature()) return plainSignature(b, senderName);
        StringBuilder sb = new StringBuilder("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:20px 0 0\"><tr><td style=\"padding:0\">")
                .append(stripe(b, 24, 3, 3)).append("</td></tr><tr><td style=\"padding:10px 0 0;font-family:").append(b.fontStack())
                .append(";font-size:14px;line-height:1.6;color:").append(MUTED).append("\">")
                .append("<strong style=\"color:").append(b.footerBg()).append("\">").append(EmailLayout.esc(senderName)).append("</strong><br>")
                .append(wordmark(b)).append(" · ").append("<a href=\"").append(attr(b.siteUrl())).append("\" style=\"color:").append(b.primary()).append("\">")
                .append(EmailLayout.esc(b.siteUrl().replaceFirst("^https?://", ""))).append("</a>");
        if (signatureLogo && notBlank(b.logoUrl())) {
            sb.append("<br><img src=\"").append(attr(b.logoUrl())).append("\" alt=\"").append(attr(b.name()))
                    .append("\" width=\"96\" style=\"display:block;border:0;height:auto;margin-top:8px\">");
        }
        return sb.append("</td></tr></table>").toString();
    }

    /**
     * Chữ ký chữ thuần mặc định: một đoạn văn, tên đậm, dòng thứ hai là tên thương hiệu và website dạng chữ thường.
     * WHY: bảng dải màu, wordmark nhiều màu và ảnh là dấu hiệu của thư marketing; thư 1-1 trông như thư người viết thì
     * Gmail dễ xếp vào hộp Chính hơn tab Quảng cáo.
     */
    private String plainSignature(CrmBrand b, String senderName) {
        return "<p style=\"margin:20px 0 0;font-family:" + b.fontStack() + ";font-size:14px;line-height:1.6;color:" + MUTED + "\">"
                + "<strong>" + EmailLayout.esc(senderName) + "</strong><br>"
                + EmailLayout.esc(b.name()) + " · "
                + "<a href=\"" + attr(b.siteUrl()) + "\" style=\"color:" + MUTED + "\">"
                + EmailLayout.esc(b.siteUrl().replaceFirst("^https?://", "")) + "</a></p>";
    }

    /**
     * Chữ ký kiểu Gmail: bảng hai cột, logo nhỏ bên trái (khi bật {@code app.crm.brand.signature-logo}), bên phải là tên,
     * chức danh, công ty, điện thoại, Zalo, website và một dòng ghi chú. Dùng bảng vì Outlook không hiểu flexbox.
     *
     * <p>WHY một khối duy nhất: trước đây thư LETTER có khối tên tự động cộng thêm ô chữ ký tự do nối cuối, nên khách thấy
     * hai chữ ký. Khối này thay cả hai.</p>
     */
    public String signerBlock(CrmBrand b, Signer s) {
        String font = b.fontStack();
        StringBuilder text = new StringBuilder();
        text.append("<strong style=\"font-size:15px;color:").append(b.footerBg()).append("\">").append(EmailLayout.esc(s.name().trim())).append("</strong>");
        if (notBlank(s.title())) text.append("<br>").append(EmailLayout.esc(s.title().trim()));
        text.append("<br>").append(b.brandedSignature() ? wordmark(b) : "<span style=\"font-weight:700;color:" + b.footerBg() + "\">" + EmailLayout.esc(b.name()) + "</span>");
        if (notBlank(s.legacyText())) {
            text.append("<br>").append(EmailLayout.esc(s.legacyText().trim()).replace("\n", "<br>"));
        }
        StringBuilder contact = new StringBuilder();
        if (notBlank(s.phone())) {
            contact.append(phoneLabel(s.phone(), "tel:" + dialable(s.phone()), b));
        }
        if (notBlank(s.zalo())) {
            if (contact.length() > 0) contact.append(" · ");
            contact.append("Zalo ").append(phoneLabel(s.zalo(), "https://zalo.me/" + digits(s.zalo()), b));
        }
        if (contact.length() > 0) text.append("<br>").append(contact);
        if (notBlank(b.siteUrl())) {
            text.append("<br><a href=\"").append(attr(b.siteUrl())).append("\" style=\"color:").append(b.primary()).append(";text-decoration:none\">")
                    .append(EmailLayout.esc(b.siteUrl().replaceFirst("^https?://", "").replaceFirst("/$", ""))).append("</a>");
        }
        if (notBlank(s.note())) {
            text.append("<br><span style=\"font-size:12px;color:").append(MUTED).append("\">").append(EmailLayout.esc(s.note().trim())).append("</span>");
        }

        StringBuilder sb = new StringBuilder("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:24px 0 0;border-collapse:collapse\"><tr>");
        if (signatureLogo && notBlank(b.logoUrl())) {
            sb.append("<td style=\"padding:2px 14px 0 0;vertical-align:top;border-right:3px solid ").append(b.secondary()).append("\">")
                    .append("<a href=\"").append(attr(b.siteUrl())).append("\"><img src=\"").append(attr(b.logoUrl())).append("\" alt=\"").append(attr(b.name()))
                    .append("\" width=\"120\" style=\"display:block;border:0;height:auto;width:120px\"></a></td>");
            sb.append("<td style=\"padding:0 0 0 14px;");
        } else {
            sb.append("<td style=\"padding:0 0 0 12px;border-left:3px solid ").append(b.secondary()).append(";");
        }
        sb.append("vertical-align:top;font-family:").append(font).append(";font-size:13px;line-height:1.55;color:").append(MUTED).append("\">")
                .append(text).append("</td></tr></table>");
        return sb.toString();
    }

    /** Bản chữ của {@link #signerBlock}: sau dấu {@code -- } theo quy ước chữ ký thư thuần. */
    public static String signerText(CrmBrand b, Signer s) {
        StringBuilder sb = new StringBuilder("\n\n-- \n").append(s.name().trim());
        if (notBlank(s.title())) sb.append("\n").append(s.title().trim());
        sb.append("\n").append(b.name());
        if (notBlank(s.legacyText())) sb.append("\n").append(s.legacyText().trim());
        if (notBlank(s.phone())) sb.append("\n").append(s.phone().trim());
        if (notBlank(s.zalo())) sb.append("\nZalo: ").append(s.zalo().trim());
        if (notBlank(b.siteUrl())) sb.append("\n").append(b.siteUrl());
        if (notBlank(s.note())) sb.append("\n").append(s.note().trim());
        return sb.toString();
    }

    private static String phoneLabel(String shown, String href, CrmBrand b) {
        return "<a href=\"" + attr(href) + "\" style=\"color:" + b.primary() + ";text-decoration:none\">" + EmailLayout.esc(shown.trim()) + "</a>";
    }

    /** Số để quay: giữ dấu + đầu và chữ số. */
    private static String dialable(String phone) {
        String t = phone.trim();
        return (t.startsWith("+") ? "+" : "") + digits(t);
    }

    private static String digits(String phone) {
        return phone.replaceAll("[^0-9]", "");
    }

    /** Tên thương hiệu in đậm màu chính. Riêng "MoovPark" giữ cách viết hai màu "Moov" + "Park" của logo. */
    private static String wordmark(CrmBrand b) {
        if ("MoovPark".equals(b.name())) {
            return "<span style=\"font-weight:800;color:" + b.primary() + "\">Moov</span><span style=\"font-weight:800;color:" + ORANGE_TEXT + "\">Park</span>";
        }
        return "<span style=\"font-weight:800;color:" + b.primary() + "\">" + EmailLayout.esc(b.name()) + "</span>";
    }

    // ───────────────────────── NEWSLETTER ─────────────────────────

    /** Đóng thẻ khung thư 600px, ô nền và tài liệu. Mọi hàng trước đó (kể cả chân thư) phải là {@code <tr>} đã đóng. */
    private static final String DOC_END = "</table></td></tr></table></body></html>";

    private String newsletter(Parts p) {
        CrmBrand b = brandOf(p);
        StringBuilder sb = new StringBuilder(documentStart(p, b));
        sb.append(headerRows(b));
        if (heroOk(p.heroImageUrl())) {
            sb.append("<tr><td class=\"mp-pad\" style=\"padding:28px 40px 0\"><img src=\"").append(attr(p.heroImageUrl())).append("\" alt=\"")
                    .append(attr(p.heroAlt() == null ? "" : p.heroAlt())).append("\" width=\"520\" style=\"display:block;width:100%;max-width:520px;height:auto;border:0;border-radius:12px\"></td></tr>");
        }

        sb.append("<tr><td class=\"mp-pad mp-t\" style=\"padding:28px 40px 8px;font-family:").append(b.fontStack())
                .append(";font-size:16px;line-height:26px;color:").append(b.text()).append("\">").append(p.bodyHtml()).append("</td></tr>");

        if (notBlank(p.ctaLabel()) && heroOk(p.ctaUrl())) sb.append(button(b, p.ctaLabel().trim(), p.ctaUrl()));

        sb.append(footerRows(p, b));
        return sb.append(DOC_END).toString();
    }

    /** Trọn tài liệu cho khung BLOCKS: cùng đầu tài liệu, thẻ nền và chân tài liệu như bản tin; {@code rows} là các hàng của khối. */
    public String blocksDocument(Parts p, String rows) {
        return documentStart(p, brandOf(p)) + rows + DOC_END;
    }

    /** Từ DOCTYPE tới thẻ mở của khung thư 600px (đã gồm CSS chế độ tối và chữ xem trước ẩn). */
    private String documentStart(Parts p, CrmBrand b) {
        boolean vi = isVi(p.locale());
        String lang = vi ? "vi" : "en";
        boolean darkLogo = notBlank(b.logoDarkUrl());
        StringBuilder sb = new StringBuilder(4096);
        sb.append("<!DOCTYPE html>\n<html lang=\"").append(lang).append("\" dir=\"ltr\"><head><meta charset=\"utf-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
                .append("<meta name=\"color-scheme\" content=\"light dark\"><meta name=\"supported-color-schemes\" content=\"light dark\">")
                .append("<title>").append(EmailLayout.esc(p.subject())).append("</title>")
                .append("<style>")
                // Chế độ tối: đổi nền và chữ qua class. Có logo bản tối thì đổi sang bản đó; không có thì đặt logo trên ô trắng
                // để logo nền trong suốt vẫn đọc được.
                .append("@media (prefers-color-scheme:dark){.mp-bg{background:#0b1220!important}.mp-card{background:#111a2b!important}")
                .append(".mp-t{color:#c9d4df!important}.mp-h{color:#ffffff!important}.mp-soft-c{background:#13324a!important}.mp-soft-o{background:#3a2414!important}")
                .append(darkLogo ? ".mp-logo-l{display:none!important}.mp-logo-d{display:block!important;max-height:none!important;overflow:visible!important}"
                        : ".mp-logo{background:#ffffff!important}")
                .append("}")
                .append("[data-ogsc] .mp-bg{background:#0b1220!important}[data-ogsc] .mp-card{background:#111a2b!important}[data-ogsc] .mp-t{color:#c9d4df!important}")
                .append("@media (max-width:620px){.mp-pad{padding-left:20px!important;padding-right:20px!important}.mp-btn a{display:block!important;text-align:center!important}.mp-col{display:block!important;width:100%!important;padding:0 0 12px!important}}")
                .append("</style></head>")
                .append("<body class=\"mp-bg\" style=\"margin:0;padding:0;background-color:").append(b.pageBg()).append("\">");
        if (notBlank(p.preheader())) {
            // Chữ xem trước ẩn, kèm ký tự đệm để hộp thư không kéo nội dung thư lên làm dòng xem trước.
            sb.append("<div style=\"display:none;max-height:0;overflow:hidden;opacity:0;font-size:1px;line-height:1px;color:").append(b.pageBg())
                    .append("\">").append(EmailLayout.esc(p.preheader().trim())).append("&#847;&zwnj;&nbsp;".repeat(40)).append("</div>");
        }
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"mp-bg\" bgcolor=\"")
                .append(b.pageBg()).append("\"><tr><td align=\"center\" style=\"padding:24px 12px\">")
                .append("<table role=\"presentation\" width=\"600\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" class=\"mp-card\" bgcolor=\"#ffffff\" ")
                .append("style=\"width:100%;max-width:600px;background-color:#ffffff;border-radius:16px;overflow:hidden\">");

        return sb.toString();
    }

    /** Hàng logo và dải 3 màu ở đầu thư. */
    String headerRows(CrmBrand b) {
        StringBuilder sb = new StringBuilder();
        boolean darkLogo = notBlank(b.logoDarkUrl());
        // Header: logo + dải 3 màu (phụ / chính / nhấn, tỷ lệ 50/30/20) dựng bằng ô màu đặc, không ảnh.
        sb.append("<tr><td class=\"mp-pad\" style=\"padding:28px 40px 20px\"><a href=\"").append(attr(b.siteUrl())).append("\">");
        if (notBlank(b.logoUrl())) {
            String width = String.valueOf(b.logoWidth());
            sb.append("<span class=\"mp-logo\" style=\"display:inline-block;border-radius:8px\"><img class=\"mp-logo-l\" src=\"").append(attr(b.logoUrl()))
                    .append("\" alt=\"").append(attr(b.name())).append("\" width=\"").append(width)
                    .append("\" style=\"display:block;border:0;height:auto;max-width:").append(width).append("px\">");
            if (darkLogo) {
                // Ẩn mặc định (không hiện ở hộp thư không hỗ trợ media query); chế độ tối bật lên qua CSS ở trên.
                sb.append("<img class=\"mp-logo-d\" src=\"").append(attr(b.logoDarkUrl())).append("\" alt=\"").append(attr(b.name()))
                        .append("\" width=\"").append(width).append("\" style=\"display:none;max-height:0;overflow:hidden;border:0;height:auto;max-width:")
                        .append(width).append("px\">");
            }
            sb.append("</span>");
        } else {
            // Chưa có logo: tên thương hiệu bằng chữ, để đầu thư không trống và không có ảnh hỏng.
            sb.append("<span style=\"font-family:").append(b.fontStack()).append(";font-size:22px;font-weight:800;color:").append(b.footerBg())
                    .append("\">").append(EmailLayout.esc(b.name())).append("</span>");
        }
        sb.append("</a></td></tr>").append("<tr><td>").append(stripe(b, 0, 6, 0)).append("</td></tr>");

        return sb.toString();
    }

    /**
     * Hàng chân thư (gồm cả hàng đệm phía trên): tên công ty, pháp nhân, chữ thêm, mạng xã hội, lý do nhận thư, huỷ đăng
     * ký, chính sách bảo mật. Trả về các {@code <tr>} ĐÃ ĐÓNG: khối chân thư có thể đứng ở bất kỳ vị trí nào mà không làm
     * các hàng sau nó bị lồng vào trong ô chân thư.
     */
    String footerRows(Parts p, CrmBrand b) {
        boolean vi = isVi(p.locale());
        StringBuilder sb = new StringBuilder();
        // Chân thư: dải màu đậm, tên công ty, pháp nhân + địa chỉ, mạng xã hội, lý do nhận thư và huỷ đăng ký.
        String company = notBlank(b.companyName()) ? b.companyName() : b.name();
        sb.append("<tr><td style=\"padding:28px 0 0\"></td></tr><tr><td class=\"mp-pad\" bgcolor=\"").append(b.footerBg())
                .append("\" style=\"padding:24px 40px;background-color:").append(b.footerBg()).append(";font-family:").append(b.fontStack())
                .append(";font-size:12px;line-height:18px;color:#c9dcef\">")
                .append("<strong style=\"font-size:14px;color:#ffffff\">").append(EmailLayout.esc(company)).append("</strong>");
        if (notBlank(b.tagline())) sb.append(" · ").append(EmailLayout.esc(b.tagline()));
        if (notBlank(p.senderIdentity())) sb.append("<br>").append(EmailLayout.esc(p.senderIdentity().trim()));
        if (notBlank(b.footerText())) sb.append("<br>").append(EmailLayout.esc(b.footerText().trim()).replace("\n", "<br>"));
        String social = socialLinks(b, "#8fdcec");
        if (!social.isEmpty()) sb.append("<br>").append(social);
        if (p.unsubscribeUrl() != null) {
            sb.append("<br><br>").append(vi ? "Bạn nhận thư này vì trung tâm đã đăng ký nhận tin từ " : "You are receiving this because your center signed up for ")
                    .append(EmailLayout.esc(b.name())).append(vi ? ". " : " updates. ")
                    .append("<a href=\"").append(attr(p.unsubscribeUrl())).append("\" style=\"color:#8fdcec;text-decoration:underline\">")
                    .append(vi ? "Huỷ đăng ký" : "Unsubscribe").append("</a>");
        }
        if (notBlank(b.privacyUrl())) {
            sb.append(" · <a href=\"").append(attr(b.privacyUrl())).append("\" style=\"color:#8fdcec;text-decoration:underline\">")
                    .append(vi ? "Chính sách bảo mật" : "Privacy policy").append("</a>");
        }
        return sb.append("</td></tr>").toString();
    }

    /** Liên kết mạng xã hội dạng chữ, ngăn bằng dấu chấm giữa. Chỉ https và chỉ mạng trong danh sách cho phép. */
    static String socialLinks(CrmBrand b, String linkColor) {
        if (b.social() == null || b.social().isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (var label : CrmBrand.SOCIAL_LABELS.entrySet()) {
            String url = b.social().get(label.getKey());
            if (!heroOk(url)) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append("<a href=\"").append(attr(url)).append("\" style=\"color:").append(linkColor).append(";text-decoration:underline\">").append(label.getValue()).append("</a>");
        }
        return sb.toString();
    }

    /** Nút chính dạng "bulletproof": ô bảng có màu nền + VML cho Outlook Windows (không hiểu bo góc của thẻ a). */
    private String button(CrmBrand b, String label, String url) {
        return buttonRow(b, label, url, "left", "8px 40px 0");
    }

    /** Hàng chứa nút chính. {@code align} left/center/right; {@code padding} là padding của ô ngoài. */
    String buttonRow(CrmBrand b, String label, String url, String align, String padding) {
        String l = EmailLayout.esc(label);
        String u = attr(url);
        String fill = b.accent();
        String ink = b.onAccent();
        return "<tr><td class=\"mp-pad\" style=\"padding:" + padding + "\"><table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" align=\"" + align + "\" class=\"mp-btn\"><tr>"
                + "<td bgcolor=\"" + fill + "\" style=\"border-radius:999px;background-color:" + fill + "\">"
                + "<!--[if mso]><v:roundrect xmlns:v=\"urn:schemas-microsoft-com:vml\" xmlns:w=\"urn:schemas-microsoft-com:office:word\" href=\"" + u
                + "\" style=\"height:48px;v-text-anchor:middle;width:240px\" arcsize=\"50%\" stroke=\"f\" fillcolor=\"" + fill
                + "\"><w:anchorlock/><center style=\"color:" + ink + ";font-family:Arial,sans-serif;font-size:16px;font-weight:bold\">" + l
                + "</center></v:roundrect><![endif]--><!--[if !mso]><!-->"
                + "<a href=\"" + u + "\" style=\"display:inline-block;padding:14px 32px;font-family:" + b.fontStack() + ";font-size:16px;font-weight:700;line-height:20px;color:"
                + ink + ";text-decoration:none;border-radius:999px;background-color:" + fill + "\">" + l + "</a><!--<![endif]-->"
                + "</td></tr></table></td></tr>";
    }

    /** Dải 3 màu. {@code width} = 0 nghĩa là chiếm hết bề ngang (chia 50/30/20); khác 0 là ba ô vuông nhỏ cố định. */
    private static String stripe(CrmBrand b, int width, int height, int fixedCells) {
        String cell = "<td %s height=\"" + height + "\" bgcolor=\"%s\" style=\"height:" + height + "px;font-size:0;line-height:0;background-color:%s\">&nbsp;</td>";
        if (fixedCells > 0) {
            int each = width / fixedCells;
            String w = "width=\"" + each + "\"";
            return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                    + cell.formatted(w, b.secondary(), b.secondary()) + cell.formatted(w, b.primary(), b.primary())
                    + cell.formatted(w, b.accent(), b.accent()) + "</tr></table>";
        }
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>"
                + cell.formatted("width=\"50%\"", b.secondary(), b.secondary()) + cell.formatted("width=\"30%\"", b.primary(), b.primary())
                + cell.formatted("width=\"20%\"", b.accent(), b.accent()) + "</tr></table>";
    }

    // ───────────────────────── markdown → HTML có style ─────────────────────────

    private static HtmlRenderer renderer(boolean newsletter, CrmBrand brand) {
        HtmlRenderer.Builder b = HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true)
                .attributeProviderFactory(ctx -> new Styles(newsletter, brand));
        if (newsletter) {
            b.nodeRendererFactory(ctx -> new BoxRenderer(ctx, brand));
        }
        return b.build();
    }

    /** Gắn style inline theo thẻ (hộp thư không đọc được CSS ngoài, và nhiều cái bỏ cả thẻ style). */
    private static final class Styles implements AttributeProvider {
        private final boolean newsletter;
        private final CrmBrand brand;

        Styles(boolean newsletter, CrmBrand brand) {
            this.newsletter = newsletter;
            this.brand = brand;
        }

        @Override
        public void setAttributes(Node node, String tagName, Map<String, String> attributes) {
            String heading = newsletter ? brand.footerBg() : "#111827";
            switch (tagName) {
                case "h1" -> style(attributes, "margin:0 0 12px;font-size:28px;line-height:36px;font-weight:800;color:" + heading, newsletter ? "mp-h" : null);
                case "h2" -> style(attributes, "margin:24px 0 8px;font-size:20px;line-height:28px;font-weight:700;color:" + heading, newsletter ? "mp-h" : null);
                case "h3" -> style(attributes, "margin:20px 0 6px;font-size:17px;line-height:24px;font-weight:700;color:" + heading, newsletter ? "mp-h" : null);
                case "p" -> {
                    if (!(node.getParent() instanceof ListItem)) style(attributes, "margin:0 0 16px", null);
                }
                case "a" -> style(attributes, "color:" + brand.primary() + ";text-decoration:underline", null);
                case "ul" -> style(attributes, "margin:0 0 16px;padding-left:22px", null);
                case "ol" -> style(attributes, "margin:0 0 16px;padding-left:22px", null);
                case "li" -> style(attributes, "margin:0 0 6px", null);
                case "img" -> style(attributes, "max-width:100%;height:auto;border:0" + (newsletter ? ";border-radius:12px" : ""), null);
                case "hr" -> style(attributes, "border:0;border-top:1px solid #dce4ec;margin:24px 0", null);
                case "blockquote" -> style(attributes, "margin:0 0 16px;padding:8px 16px;border-left:3px solid " + brand.secondary() + ";color:" + MUTED, null);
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
        private final CrmBrand brand;

        BoxRenderer(HtmlNodeRendererContext context, CrmBrand brand) {
            this.brand = brand;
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
            String soft = event ? brand.accentSoft() : brand.secondarySoft();
            raw("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 20px\"><tr><td class=\"",
                    event ? "mp-soft-o" : "mp-soft-c", "\" bgcolor=\"", soft,
                    "\" style=\"padding:16px 20px;border-radius:12px;background-color:", soft,
                    ";font-size:15px;line-height:24px;color:", brand.footerBg(), "\">");
            renderChildren(quote);
            raw("</td></tr></table>");
        }

        private void numbered(OrderedList list) {
            int n = Math.max(1, list.getStartNumber());
            for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
                raw("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:0 0 14px\"><tr>",
                        "<td width=\"52\" valign=\"top\" style=\"padding:0 12px 0 0\"><table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>",
                        "<td width=\"40\" height=\"40\" align=\"center\" class=\"mp-soft-c\" bgcolor=\"", brand.secondarySoft(),
                        "\" style=\"width:40px;height:40px;border-radius:12px;background-color:", brand.secondarySoft(),
                        ";font-size:15px;font-weight:800;color:", brand.primary(), "\">", String.format("%02d", n++), "</td></tr></table></td>",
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

    static String attr(String s) {
        return EmailLayout.esc(s == null ? "" : s.trim()).replace("\"", "&quot;");
    }
}
