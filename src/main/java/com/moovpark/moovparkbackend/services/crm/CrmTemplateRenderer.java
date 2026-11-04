package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Biến template markdown thành thư HTML + bản text cho một khách cụ thể, trong khung thương hiệu của {@link CrmEmailLayout}.
 *
 * <p>WHY không dùng {@link EmailLayout#wrap}: khung đó có dòng chân "automated message, please do not reply" —
 * đúng với mail hệ thống nhưng sai với thư sales/MKT, nơi ta MUỐN khách trả lời.</p>
 *
 * <p>An toàn chèn mã: (1) {@code escapeHtml(true)} biến HTML thô trong markdown thành chữ, nên MKT không chèn
 * được thẻ {@code <script>}; (2) {@code sanitizeUrls(true)} bỏ link {@code javascript:}; (3) giá trị biến được
 * thế vào SAU khi render và luôn qua {@code esc}, nên tên trung tâm chứa {@code <} hay {@code *} không phá được thư.</p>
 *
 * <p>Biến viết {@code {{tên}}} hoặc {@code {{tên|chữ dự phòng}}}: khách thiếu giá trị thì dùng chữ dự phòng; không có chữ
 * dự phòng thì để trống và biến được báo ở {@link Rendered#missing()} để màn xem trước cảnh báo trước khi gửi.</p>
 */
@Component
public class CrmTemplateRenderer {

    /** {{name}} hoặc {{name|fallback}}; tên chỉ gồm chữ thường và gạch dưới. */
    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*([a-z_]+)\\s*(?:\\|([^{}]*))?}}");

    /** Các biến có hỗ trợ, theo thứ tự hiển thị trong trình soạn. */
    public static final List<Variable> VARIABLE_DEFINITIONS = List.of(
            new Variable("center_name", "Khách hàng", "Tên trung tâm của khách", "Trung tâm Sao Mai", true),
            new Variable("contact_name", "Khách hàng", "Tên người liên hệ", "Chị Lan", true),
            new Variable("province", "Khách hàng", "Tỉnh/thành của khách", "Hà Nội", false),
            new Variable("owner_name", "Người phụ trách", "Tên sales đang phụ trách khách", "Nguyễn Minh", false),
            new Variable("sender_name", "Người gửi", "Tên người gửi thư (người bấm gửi hoặc người tạo chiến dịch)",
                    "Trần Hà", false));

    /** Tên biến để renderer kiểm tra thiếu dữ liệu; suy từ {@link #VARIABLE_DEFINITIONS}, không chép tay lần hai. */
    public static final List<String> VARIABLES = VARIABLE_DEFINITIONS.stream().map(Variable::name).toList();

    /**
     * Mô tả một biến cho trình soạn mẫu.
     *
     * @param required true = nên có dữ liệu để thư không trống; không phải ràng buộc cứng, vì mẫu vẫn có thể dùng
     *                 chữ dự phòng {@code {{biến|chữ dự phòng}}}
     */
    public record Variable(String name, String group, String description, String example, boolean required) {}

    private final CrmEmailLayout layoutBuilder;

    public CrmTemplateRenderer() {
        this(CrmEmailLayout.withDefaults());
    }

    @Autowired
    public CrmTemplateRenderer(CrmEmailLayout layoutBuilder) {
        this.layoutBuilder = layoutBuilder;
    }

    /**
     * Thư đã dựng xong, sẵn sàng đưa cho {@code MailGateway}.
     *
     * @param missing tên các biến không có giá trị và không có chữ dự phòng (đã thay bằng chuỗi rỗng)
     */
    public record Rendered(String subject, String html, String text, List<String> missing) {
        public Rendered(String subject, String html, String text) {
            this(subject, html, text, List.of());
        }
    }

    /** Dữ liệu ngoài hồ sơ khách mà biến cần: người gửi và người phụ trách (tên hiển thị). */
    public record Context(String senderName, String ownerName) {
        public static final Context NONE = new Context(null, null);
    }

    /** @param unsubscribeUrl link huỷ đăng ký; bắt buộc với thư chiến dịch (Gmail/Yahoo và NĐ 91/2020), null với thư 1-1 */
    public Rendered render(CrmTemplate template, CrmContact contact, String unsubscribeUrl) {
        return render(template, contact, unsubscribeUrl, null, Context.NONE);
    }

    /** Thư chiến dịch: thêm dòng tên công ty + địa chỉ ở chân thư (điều kiện của Resend và luật thư quảng cáo). */
    public Rendered render(CrmTemplate template, CrmContact contact, String unsubscribeUrl, String senderIdentity) {
        return render(template, contact, unsubscribeUrl, senderIdentity, Context.NONE);
    }

    public Rendered render(CrmTemplate template, CrmContact contact, String unsubscribeUrl, String senderIdentity, Context context) {
        CrmTemplateLayout layout = template.getLayout() != null ? template.getLayout() : CrmTemplateLayout.defaultFor(template.getKind());
        return build(layout, template.getSubject(), template.getBodyMarkdown(), template.getPreheader(),
                template.getHeroImageUrl(), template.getHeroAlt(), template.getCtaLabel(), template.getCtaUrl(),
                template.getLocale(), contact, unsubscribeUrl, senderIdentity, context);
    }

    /** Dùng cho xem trước và cho thư soạn tay không qua template (khung thư tay LETTER). */
    public Rendered render(String subject, String bodyMarkdown, CrmContact contact, String unsubscribeUrl) {
        return render(subject, bodyMarkdown, contact, unsubscribeUrl, Context.NONE);
    }

    public Rendered render(String subject, String bodyMarkdown, CrmContact contact, String unsubscribeUrl, Context context) {
        return build(CrmTemplateLayout.LETTER, subject, bodyMarkdown, null, null, null, null, null, null, contact,
                unsubscribeUrl, null, context);
    }

    /** Xem trước một mẫu đang soạn (chưa lưu): đủ các trường khung như khi lưu rồi gửi. */
    public Rendered render(CrmTemplateLayout layout, String subject, String bodyMarkdown, String preheader, String heroUrl,
                           String heroAlt, String ctaLabel, String ctaUrl, String locale, CrmContact contact,
                           String unsubscribeUrl, String senderIdentity, Context context) {
        return build(layout, subject, bodyMarkdown, preheader, heroUrl, heroAlt, ctaLabel, ctaUrl, locale, contact,
                unsubscribeUrl, senderIdentity, context);
    }

    private Rendered build(CrmTemplateLayout layout, String subject, String bodyMarkdown, String preheader, String heroUrl,
                           String heroAlt, String ctaLabel, String ctaUrl, String locale, CrmContact contact,
                           String unsubscribeUrl, String senderIdentity, Context context) {
        Set<String> missing = new LinkedHashSet<>();
        Function<String, String> raw = name -> value(name, contact, context);

        // Tiêu đề trước: danh sách biến thiếu hiện theo thứ tự người soạn đọc (tiêu đề, thân, preheader, nút).
        String renderedSubject = substitute(subject == null ? "" : subject, raw, false, missing).replaceAll("[\\r\\n]+", " ").trim();
        String body = substitute(layoutBuilder.body(bodyMarkdown, layout), raw, true, missing);
        String renderedPreheader = preheader == null ? null : substitute(preheader, raw, false, missing).replaceAll("[\\r\\n]+", " ").trim();
        String renderedCta = ctaLabel == null ? null : substitute(ctaLabel, raw, false, missing).replaceAll("[\\r\\n]+", " ").trim();

        String senderName = context == null ? null : context.senderName();
        CrmEmailLayout.Parts parts = new CrmEmailLayout.Parts(renderedSubject, body, renderedPreheader, heroUrl, heroAlt,
                renderedCta, ctaUrl, unsubscribeUrl, senderIdentity, senderName, locale);
        String html = layoutBuilder.wrap(layout, parts);
        return new Rendered(renderedSubject, html, plainText(layout, body, parts), List.copyOf(missing));
    }

    /**
     * Bản text của thư. Dựng từ phần thân và các dòng chân thư, KHÔNG từ trọn HTML: tài liệu bản tin có thẻ style,
     * chữ xem trước ẩn và ô số... cho ra rác nếu chỉ bỏ thẻ.
     */
    private static String plainText(CrmTemplateLayout layout, String bodyHtml, CrmEmailLayout.Parts p) {
        StringBuilder sb = new StringBuilder(EmailLayout.toPlainText(bodyHtml));
        if (layout == CrmTemplateLayout.NEWSLETTER && p.ctaLabel() != null && !p.ctaLabel().isBlank() && CrmEmailLayout.heroOk(p.ctaUrl())) {
            sb.append("\n\n").append(p.ctaLabel()).append(": ").append(p.ctaUrl());
        }
        if (p.senderName() != null && !p.senderName().isBlank() && layout == CrmTemplateLayout.LETTER) {
            sb.append("\n\n-- \n").append(p.senderName().trim()).append("\nMoovPark");
        }
        if (p.unsubscribeUrl() != null) {
            boolean vi = p.locale() == null || p.locale().isBlank() || p.locale().toLowerCase(Locale.ROOT).startsWith("vi");
            sb.append("\n\n").append(vi ? "Huỷ đăng ký: " : "Unsubscribe: ").append(p.unsubscribeUrl());
            if (p.senderIdentity() != null && !p.senderIdentity().isBlank()) sb.append("\n").append(p.senderIdentity().trim());
        }
        return sb.toString();
    }

    /** Thay mọi biến trong {@code text}. {@code escapeValues}: true với HTML (thân thư), false với chữ thuần (tiêu đề). */
    private static String substitute(String text, Function<String, String> value, boolean escapeValues, Set<String> missing) {
        Matcher m = VARIABLE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String name = m.group(1);
            String fallback = m.group(2);
            String v = value.apply(name);
            boolean fromData = v != null && !v.isBlank();
            if (!fromData) {
                if (fallback != null && !fallback.isBlank()) {
                    v = fallback.trim();
                } else {
                    // Biến lạ hoặc thiếu giá trị đều để trống; chỉ báo thiếu với biến mà hệ thống biết.
                    if (VARIABLES.contains(name)) missing.add(name);
                    v = "";
                }
            }
            // Chỉ escape giá trị lấy từ dữ liệu khách: chữ dự phòng nằm trong markdown nên commonmark đã escape rồi,
            // escape thêm lần nữa sẽ hiện "&amp;" ra cho khách.
            String piece = fromData && escapeValues ? escValue(v) : v;
            m.appendReplacement(out, Matcher.quoteReplacement(piece));
        }
        m.appendTail(out);
        return out.toString();
    }

    /**
     * Escape giá trị khách để chèn vào HTML đã render. {@link EmailLayout#esc} chỉ escape {@code & < >}, không đủ khi biến
     * nằm trong thuộc tính (vd link markdown {@code [Xem](https://x.vn/c?n={{center_name}})} thành {@code href="..."}):
     * dấu {@code "} trong tên trung tâm (nhập qua form công khai) sẽ đóng thuộc tính và chèn thêm thuộc tính vào thẻ {@code <a>}.
     * Bản text vẫn đọc đúng vì {@code toPlainText} đổi {@code &quot;} về dấu nháy.
     */
    private static String escValue(String v) {
        return EmailLayout.esc(v).replace("\"", "&quot;");
    }

    private static String value(String name, CrmContact contact, Context context) {
        return switch (name) {
            case "center_name" -> contact.getCenterName();
            case "contact_name" -> contact.getContactName();
            case "province" -> contact.getProvince();
            case "owner_name" -> context == null ? null : context.ownerName();
            case "sender_name" -> context == null ? null : context.senderName();
            default -> null;
        };
    }
}
