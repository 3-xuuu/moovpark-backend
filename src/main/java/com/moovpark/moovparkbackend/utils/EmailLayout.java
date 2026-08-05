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
 * <p><b>WHY {@code cid:logo}?</b> {@code EmailServiceImpl.sendEmail} tu dong dinh kem
 * logo dang inline attachment khi thay chuoi nay trong HTML (xem nhanh
 * {@code htmlContent.contains("cid:logo")}). Nho vay logo hien duoc ca khi client chan
 * anh tu domain ngoai — khac han nhung link {@code <img src="https://...">}.</p>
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
        String titleBlock = (title == null || title.isBlank()) ? "" : """
                <h1 style="margin:0 0 20px;font-size:20px;line-height:1.35;font-weight:700;color:%s">%s</h1>
                """.formatted(BRAND_NAVY, title);

        return """
                <div style="background-color:%s;padding:32px 12px;margin:0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif">
                  <table role="presentation" cellpadding="0" cellspacing="0" border="0" width="100%%" style="max-width:600px;margin:0 auto;border-collapse:collapse;background-color:#ffffff;border:1px solid %s">
                    <tr>
                      <td style="background-color:%s;padding:24px 32px;text-align:center">
                        <img src="cid:logo" alt="MoovPark" width="150" style="display:block;margin:0 auto;width:150px;max-width:60%%;height:auto;border:0">
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px">
                        %s%s
                      </td>
                    </tr>
                    <tr>
                      <td style="background-color:#fafafa;border-top:1px solid %s;padding:20px 32px;text-align:center">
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
                """.formatted(PAGE_BG, BORDER, BRAND_NAVY, titleBlock, bodyHtml,
                        BORDER, MUTED, MUTED, Year.now().getValue());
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
        return """
                <table role="presentation" cellpadding="0" cellspacing="0" border="0" style="margin:0 0 20px">
                  <tr><td style="background-color:%s;padding:13px 28px">
                    <a href="%s" style="font-size:15px;font-weight:600;color:#ffffff;text-decoration:none;display:inline-block">%s</a>
                  </td></tr>
                </table>
                """.formatted(ACCENT, href, label);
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

    /** Escape toi thieu chong HTML injection cho field do user nhap. */
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
