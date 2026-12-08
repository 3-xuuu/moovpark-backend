package com.moovpark.moovparkbackend.utils;

import java.time.Year;

/**
 * Khung HTML dung chung cho MOI email he thong gui di.
 *
 * <p><b>WHY tach util thay vi moi service tu viet khung?</b> Truoc day 10 cho gui mail
 * moi cho tu dung mot kieu: co cho la the {@code <p>} tran khong style, co cho card
 * trang bo goc, co cho header xanh — cung mot thuong hieu ma khach nhan duoc 3-4 kieu
 * mail khac han nhau. Gio moi email di qua {@link #wrap} → 1 nguon chan ly duy nhat,
 * doi nhan dien chi sua 1 file.</p>
 *
 * <p><b>WHY inline style het (khong dung {@code <style>} tag / class)?</b> Gmail va
 * Outlook strip phan lon CSS trong {@code <head>}; chi style inline tren tung the moi
 * song sot. Do la ly do file nay dai va lap — co y, khong phai thieu refactor.</p>
 *
 * <p><b>WHY header la wordmark CHU, khong phai anh?</b> Truoc day header dung
 * {@code <img src="cid:logo">} + inline attachment. Ba van de: (1) part anh nam trong
 * {@code multipart/mixed} nen Gmail liet ke no vao thanh dinh kem — khach thay mail xac
 * thuc ma co file la; (2) moi client chan anh mac dinh deu ra o vuong vo; (3) body ngan
 * (vd 6 so OTP) + 1 anh dinh kem la dung khuon mau spam, day diem SpamAssassin len.
 * Chu thuan render 100% o moi client, khong ton MIME part nao. Doi nhan dien thi sua
 * mau/chu o {@link #wrap} — van 1 nguon chan ly.</p>
 *
 * <p><b>KHONG dung emoji trong subject/body.</b> Emoji render lech font giua cac mail
 * client, va lam mail giao dich trong thieu nghiem tuc. Dung nhan chu ({@link #badge})
 * khi can nhan manh trang thai.</p>
 */
public final class EmailLayout {

    private EmailLayout() {}

    /** Navy nen logo — trung mau nen file logo_moovpark_holding.png nen header lien mach. */
    private static final String BRAND_NAVY = "#0b1f3a";
    private static final String ACCENT = "#127BF9";
    private static final String TEXT = "#1f2937";
    private static final String MUTED = "#6b7280";
    private static final String BORDER = "#e5e7eb";
    private static final String PAGE_BG = "#f1f3f5";

    /**
     * Boc noi dung vao khung thuong hieu MoovPark.
     *
     * @param title    Tieu de lon dau than mail. Rong/null → an hang tieu de.
     * @param bodyHtml HTML phan than (dung {@link #p}, {@link #table}, {@link #button}... de dung).
     */
    public static String wrap(String title, String bodyHtml) {
        return wrap(title, bodyHtml, null);
    }

    /**
     * Thương hiệu riêng cho một nhóm thư (thư vé của một sự kiện). Mọi trường có thể null = dùng MoovPark.
     *
     * @param logoUrl    URL ảnh đã tải lên kho công khai; thay chữ "MoovPark" ở dải đầu thư.
     * @param accent     #RRGGBB, màu nút.
     * @param background #RRGGBB, màu dải đầu thư.
     * @param footerText văn bản thuần, đặt phía trên dòng thông báo tự động.
     * @param name       tên hiển thị của thương hiệu (tên sự kiện), làm chữ thay thế của logo: Gmail và Outlook chặn ảnh từ xa
     *                   theo mặc định, khi đó dải đầu thư phải còn chữ để người nhận biết thư của ai.
     */
    public record Brand(String logoUrl, String accent, String background, String footerText, String name) {
        public Brand(String logoUrl, String accent, String background, String footerText) {
            this(logoUrl, accent, background, footerText, null);
        }
    }

    public static String wrap(String title, String bodyHtml, Brand brand) {
        String headerBg = brand != null && ColorContrast.isHex(brand.background()) ? brand.background() : BRAND_NAVY;
        String headerContent = brand != null && brand.logoUrl() != null && !brand.logoUrl().isBlank()
                ? "<img src=\"" + escAttr(brand.logoUrl()) + "\" alt=\"" + escAttr(brand.name()) + "\" style=\"display:inline-block;max-height:56px;max-width:260px;border:0\">"
                : "<span style=\"display:inline-block;font-size:24px;line-height:1;font-weight:700;letter-spacing:0.5px;color:"
                        + ColorContrast.readableText(headerBg) + "\">MoovPark</span>";
        String brandFooter = brand != null && brand.footerText() != null && !brand.footerText().isBlank()
                ? "<p style=\"margin:0 0 10px;font-size:13px;line-height:1.6;color:" + TEXT + ";white-space:pre-line\">" + esc(brand.footerText()) + "</p>"
                : "";
        String titleBlock = (title == null || title.isBlank()) ? "" : """
                <h1 style="margin:0 0 20px;font-size:20px;line-height:1.35;font-weight:700;color:%s">%s</h1>
                """.formatted(BRAND_NAVY, title);

        return """
                <div style="background-color:%s;padding:32px 12px;margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif">
                  <table role="presentation" cellpadding="0" cellspacing="0" border="0" width="100%%" style="max-width:600px;margin:0 auto;border-collapse:collapse;background-color:#ffffff;border:1px solid %s">
                    <tr>
                      <td style="background-color:%s;padding:24px 32px;text-align:center">
                        %s
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px">
                        %s%s
                      </td>
                    </tr>
                    <tr>
                      <td style="background-color:#fafafa;border-top:1px solid %s;padding:20px 32px;text-align:center">
                        %s
                        <p style="margin:0 0 6px;font-size:12px;line-height:1.6;color:%s">
                          This is an automated message from MoovPark. Please do not reply to this email.
                        </p>
                        <p style="margin:0;font-size:12px;line-height:1.6;color:%s">
                          &copy; %d MoovPark. All rights reserved.
                        </p>
                      </td>
                    </tr>
                  </table>
                </div>
                """.formatted(PAGE_BG, BORDER, headerBg, headerContent, titleBlock, bodyHtml,
                        BORDER, brandFooter, MUTED, MUTED, Year.now().getValue());
    }

    /** Doan van thuong. */
    public static String p(String html) {
        return "<p style=\"margin:0 0 14px;font-size:15px;line-height:1.65;color:%s\">%s</p>"
                .formatted(TEXT, html);
    }

    /** Doan van phu, chu nho mau xam — ghi chu, luu y nho. */
    public static String small(String html) {
        return "<p style=\"margin:0 0 14px;font-size:13px;line-height:1.6;color:%s\">%s</p>"
                .formatted(MUTED, html);
    }

    /** Tieu de muc trong than mail. */
    public static String h2(String text) {
        return "<h2 style=\"margin:26px 0 12px;font-size:15px;font-weight:700;color:%s\">%s</h2>"
                .formatted(BRAND_NAVY, text);
    }

    /**
     * Bang "nhan → gia tri" cho khoi thong tin (ma don, thoi gian, so tien...).
     *
     * @param rows cap lien tiep: nhan, gia tri, nhan, gia tri... So phan tu phai chan.
     */
    public static String table(String... rows) {
        if (rows.length % 2 != 0) {
            throw new IllegalArgumentException("EmailLayout.table expects label/value pairs");
        }
        StringBuilder sb = new StringBuilder(
                "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" width=\"100%\" "
                        + "style=\"border-collapse:collapse;background-color:#fafafa;border:1px solid " + BORDER
                        + ";margin:0 0 20px\">");
        for (int i = 0; i < rows.length; i += 2) {
            sb.append("""
                    <tr>
                      <td style="padding:11px 16px;font-size:14px;color:%s;border-bottom:1px solid %s;width:42%%;vertical-align:top">%s</td>
                      <td style="padding:11px 16px;font-size:14px;color:%s;font-weight:600;border-bottom:1px solid %s;vertical-align:top">%s</td>
                    </tr>
                    """.formatted(MUTED, BORDER, rows[i], TEXT, BORDER, rows[i + 1]));
        }
        return sb.append("</table>").toString();
    }

    /** Nut CTA chinh (nen xanh). */
    public static String button(String href, String label) {
        return button(href, label, null);
    }

    /** Nút CTA với màu nhấn riêng (#RRGGBB); null hoặc sai định dạng thì dùng xanh MoovPark. Chữ trên nút tự chọn cho đọc rõ. */
    public static String button(String href, String label, String accent) {
        String bg = ColorContrast.isHex(accent) ? accent : ACCENT;
        String fg = ColorContrast.isHex(accent) ? ColorContrast.readableText(accent) : "#ffffff";
        return """
                <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:0 0 20px">
                  <tr><td style="background-color:%s;padding:13px 28px">
                    <a href="%s" style="font-size:15px;font-weight:600;color:%s;text-decoration:none;display:inline-block">%s</a>
                  </td></tr>
                </table>
                """.formatted(bg, href, fg, label);
    }

    /** Khoi nhan manh — vien trai mau, dung cho luu y / ly do tu choi / huong dan. */
    public static String callout(String html) {
        return """
                <table role="presentation" cellpadding="0" cellspacing="0" border="0" width="100%%" style="border-collapse:collapse;margin:0 0 20px">
                  <tr><td style="background-color:#f5f8ff;border-left:3px solid %s;padding:14px 18px;font-size:14px;line-height:1.6;color:%s">%s</td></tr>
                </table>
                """.formatted(ACCENT, TEXT, html);
    }

    /** Nhan trang thai dang chu (thay cho emoji). */
    public static String badge(String text) {
        return """
                <span style="display:inline-block;background-color:#eef2ff;color:%s;font-size:12px;font-weight:700;letter-spacing:0.5px;text-transform:uppercase;padding:5px 10px;margin:0 0 16px">%s</span>
                """.formatted(ACCENT, text);
    }

    /** Danh sach gach dau dong. */
    public static String ul(String... items) {
        StringBuilder sb = new StringBuilder(
                "<ul style=\"margin:0 0 16px;padding-left:20px;font-size:15px;line-height:1.7;color:" + TEXT + "\">");
        for (String item : items) {
            sb.append("<li style=\"margin-bottom:6px\">").append(item).append("</li>");
        }
        return sb.append("</ul>").toString();
    }

    /** Danh sach danh so — cac buoc huong dan. */
    public static String ol(String... items) {
        StringBuilder sb = new StringBuilder(
                "<ol style=\"margin:0 0 16px;padding-left:20px;font-size:15px;line-height:1.7;color:" + TEXT + "\">");
        for (String item : items) {
            sb.append("<li style=\"margin-bottom:8px\">").append(item).append("</li>");
        }
        return sb.append("</ol>").toString();
    }

    /** Dong ky ten cuoi mail. */
    public static String signature() {
        return "<p style=\"margin:24px 0 0;font-size:15px;line-height:1.65;color:%s\">Best regards,<br><strong>The MoovPark Team</strong></p>"
                .formatted(TEXT);
    }

    /**
     * Thoát cho GIÁ TRỊ THUỘC TÍNH: như {@link #esc} nhưng thêm dấu nháy, nếu không một URL chứa {@code "} đóng thuộc tính sớm
     * và chèn được thuộc tính mới (vd {@code onerror=}). Dùng cho mọi dữ liệu do người dùng nhập mà đặt trong {@code src="..."}.
     */
    public static String escAttr(String s) {
        return esc(s).replace("\"", "&quot;").replace("'", "&#39;");
    }

    /** Escape toi thieu chong HTML injection cho field do user nhap. */
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * Sinh ban {@code text/plain} tu HTML da wrap.
     *
     * <p><b>WHY bat buoc phai co?</b> Mail chi co mot part {@code text/html} bi
     * SpamAssassin cham rule {@code MIME_HTML_ONLY} (+0.7~1.5 diem) — cong voi body ngan
     * kieu OTP la du de Gmail nem vao Spam. Mail hop le phai la {@code multipart/alternative}
     * gom ca hai ban. Sinh tu dong o day de 10+ cho goi mail khong phai viet tay ban thu hai
     * (viet tay = chac chan co cho quen, va se lech noi dung theo thoi gian).</p>
     *
     * <p><b>WHY regex ma khong parse DOM?</b> Input khong phai HTML tuy y tu internet — no
     * do chinh file nay sinh ra, cau truc biet truoc va khong long nhau phuc tap. Keo them
     * jsoup chi de lam viec nay la khong dang.</p>
     */
    public static String toPlainText(String html) {
        if (html == null || html.isBlank()) return "";
        String s = html;
        // Giu URL cua link: "<a href="X">Y</a>" -> "Y (X)". Neu chi strip tag thi nguoi doc
        // ban plain-text mat sach link reset password / CTA.
        s = s.replaceAll("(?is)<a\\b[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", "$2 ($1)");
        // Ranh gioi block -> xuong dong, de bang/danh sach khong dinh lien thanh mot cuc.
        s = s.replaceAll("(?i)<br\\s*/?>", "\n");
        s = s.replaceAll("(?i)</(p|div|tr|h1|h2|h3|li|ul|ol|table)>", "\n");
        s = s.replaceAll("(?i)</td>", "  ");
        s = s.replaceAll("(?s)<[^>]+>", "");
        s = s.replace("&nbsp;", " ").replace("&amp;", "&")
             .replace("&lt;", "<").replace("&gt;", ">")
             .replace("&copy;", "(c)").replace("&quot;", "\"");
        // Gom khoang trang thua do inline style / indent cua text block sinh ra.
        s = s.replaceAll("[ \\t]+", " ");
        s = s.replaceAll(" *\\n *", "\n");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }
}
