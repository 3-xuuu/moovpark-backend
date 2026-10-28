package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmTemplate;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

/**
 * Biến template markdown thành thư HTML + bản text cho một khách cụ thể.
 *
 * <p>WHY không dùng {@link EmailLayout#wrap}: khung đó có dòng chân "automated message, please do not reply"
 * — đúng với mail hệ thống nhưng sai với thư sales/MKT, nơi ta MUỐN khách trả lời. Renderer này tự dựng khung
 * tối giản, chỉ dùng lại {@link EmailLayout#esc} và {@link EmailLayout#toPlainText}.</p>
 *
 * <p>An toàn chèn mã: (1) {@code escapeHtml(true)} biến HTML thô trong markdown thành chữ, nên MKT không chèn
 * được thẻ {@code <script>}; (2) {@code sanitizeUrls(true)} bỏ link {@code javascript:}; (3) giá trị biến được
 * thế vào SAU khi render và luôn qua {@code esc}, nên tên trung tâm chứa {@code <} hay {@code *} không phá được thư.</p>
 */
@Component
public class CrmTemplateRenderer {

    private static final String VAR_CENTER = "{{center_name}}";
    private static final String VAR_CONTACT = "{{contact_name}}";

    private final Parser parser = Parser.builder().build();
    private final HtmlRenderer htmlRenderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build();

    /** Thư đã dựng xong, sẵn sàng đưa cho {@code MailGateway}. */
    public record Rendered(String subject, String html, String text) {}

    /**
     * @param unsubscribeUrl link huỷ đăng ký; bắt buộc với thư chiến dịch (Gmail/Yahoo và NĐ 91/2020), null với thư 1-1
     */
    public Rendered render(CrmTemplate template, CrmContact contact, String unsubscribeUrl) {
        return render(template.getSubject(), template.getBodyMarkdown(), contact, unsubscribeUrl, null);
    }

    /** Thư chiến dịch: thêm dòng tên công ty + địa chỉ ở chân thư (điều kiện của Resend và luật thư quảng cáo). */
    public Rendered render(CrmTemplate template, CrmContact contact, String unsubscribeUrl, String senderIdentity) {
        return render(template.getSubject(), template.getBodyMarkdown(), contact, unsubscribeUrl, senderIdentity);
    }

    /** Dùng cho xem trước và cho thư soạn tay không qua template. */
    public Rendered render(String subject, String bodyMarkdown, CrmContact contact, String unsubscribeUrl) {
        return render(subject, bodyMarkdown, contact, unsubscribeUrl, null);
    }

    private Rendered render(String subject, String bodyMarkdown, CrmContact contact, String unsubscribeUrl,
                            String senderIdentity) {
        Node document = parser.parse(bodyMarkdown == null ? "" : bodyMarkdown);
        String body = substitute(htmlRenderer.render(document), contact, true);

        String html = wrap(body, unsubscribeUrl, senderIdentity);
        return new Rendered(renderSubject(subject, contact), html, EmailLayout.toPlainText(html));
    }

    /** Tiêu đề là chữ thuần, không phải HTML: không escape, nhưng bỏ xuống dòng để không chèn được header thư. */
    private String renderSubject(String subject, CrmContact contact) {
        String s = substitute(subject == null ? "" : subject, contact, false);
        return s.replaceAll("[\\r\\n]+", " ").trim();
    }

    private String substitute(String text, CrmContact contact, boolean escapeValues) {
        String center = nullToEmpty(contact.getCenterName());
        String name = nullToEmpty(contact.getContactName());
        return text
                .replace(VAR_CENTER, escapeValues ? EmailLayout.esc(center) : center)
                .replace(VAR_CONTACT, escapeValues ? EmailLayout.esc(name) : name);
    }

    private String wrap(String body, String unsubscribeUrl, String senderIdentity) {
        String identity = senderIdentity == null || senderIdentity.isBlank() ? ""
                : "<br>" + EmailLayout.esc(senderIdentity.trim());
        String footer = unsubscribeUrl == null ? "" : """
                <p style="margin:24px 0 0;padding-top:12px;border-top:1px solid #e5e7eb;font-size:12px;line-height:1.6;color:#6b7280">
                  Bạn nhận thư này vì đã để lại thông tin với MoovPark. <a href="%s" style="color:#6b7280">Huỷ đăng ký</a>%s
                </p>
                """.formatted(EmailLayout.esc(unsubscribeUrl).replace("\"", "&quot;"), identity);

        return """
                <div style="margin:0;padding:24px 12px;background-color:#f1f3f5;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif">
                  <div style="max-width:600px;margin:0 auto;padding:28px 32px;background-color:#ffffff;font-size:15px;line-height:1.65;color:#1f2937">
                    %s%s
                  </div>
                </div>
                """.formatted(body, footer);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
