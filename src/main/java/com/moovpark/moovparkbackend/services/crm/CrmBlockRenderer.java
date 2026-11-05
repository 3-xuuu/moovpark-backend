package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.services.crm.CrmBlocks.Block;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;
import com.moovpark.moovparkbackend.utils.EmailLayout;

import java.util.List;
import java.util.function.Function;

/**
 * Dựng các khối của khung {@code BLOCKS} thành hàng bảng HTML chuẩn email (cùng khung 600px, chế độ tối và chân thư như
 * bản tin) và bản chữ thuần.
 *
 * <p>Chữ trong khối được thay biến bởi hai hàm do {@link CrmTemplateRenderer} truyền vào, để cùng một quy tắc biến, chữ
 * dự phòng và danh sách biến thiếu như mẫu thường:</p>
 * <ul>
 *   <li>{@code plain}: thay biến trong chữ chưa escape (tiêu đề, nút, chữ thay thế ảnh); kết quả được escape MỘT lần ở đây;</li>
 *   <li>{@code html}: thay biến trong HTML đã render từ markdown (giá trị biến được escape, xem {@link CrmTemplateRenderer}).</li>
 * </ul>
 * Liên kết (url, link) không thay biến: một giá trị khách chứa ký tự lạ không được phá href.
 *
 * <p>Chân thư luôn có mặt: khối {@code footer} thiếu thì tự thêm ở cuối, vì chân thư mang liên kết huỷ đăng ký và địa chỉ
 * pháp nhân mà luật yêu cầu với thư chiến dịch. Người soạn không thể gỡ chúng bằng cách xoá khối.</p>
 */
public class CrmBlockRenderer {

    /** @param rows các hàng {@code <tr>} nối liền; @param text bản chữ thuần của phần thân */
    public record Output(String rows, String text) {}

    private final CrmEmailLayout layout;

    public CrmBlockRenderer(CrmEmailLayout layout) {
        this.layout = layout;
    }

    public Output render(List<Block> blocks, CrmEmailLayout.Parts footerParts, CrmBrand b,
                         Function<String, String> plain, Function<String, String> html) {
        StringBuilder rows = new StringBuilder();
        StringBuilder text = new StringBuilder();
        boolean footer = false;
        for (Block block : blocks) {
            if ("footer".equals(block.type())) footer = true;
            rows.append(topLevel(block, b, footerParts, plain, html, text));
        }
        // Thiếu khối chân thư thì thêm: chân thư là phần bắt buộc về mặt pháp lý, không phải trang trí.
        if (!footer) rows.append(layout.footerRows(footerParts, b));
        return new Output(rows.toString(), text.toString().trim());
    }

    private String topLevel(Block block, CrmBrand b, CrmEmailLayout.Parts parts, Function<String, String> plain,
                            Function<String, String> html, StringBuilder text) {
        return switch (block.type()) {
            case "header" -> layout.headerRows(b);
            case "footer" -> layout.footerRows(parts, b);
            case "social" -> {
                String links = CrmEmailLayout.socialLinks(b, b.primary());
                yield links.isEmpty() ? "" : "<tr><td class=\"mp-pad\" style=\"padding:16px 40px 0;font-family:" + b.fontStack()
                        + ";font-size:14px;text-align:" + align(block) + "\">" + links + "</td></tr>";
            }
            case "columns" -> columns(block, b, plain, html, text);
            default -> simple(block, b, false, plain, html, text);
        };
    }

    private String columns(Block block, CrmBrand b, Function<String, String> plain, Function<String, String> html, StringBuilder text) {
        StringBuilder sb = new StringBuilder("<tr><td class=\"mp-pad\" style=\"padding:16px 40px 0\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\"><tr>");
        List<List<Block>> cols = block.columns();
        for (int i = 0; i < cols.size(); i++) {
            // Khoảng cách giữa hai cột: mỗi cột chừa 8px phía trong; trên điện thoại lớp mp-col xếp chúng chồng lên nhau.
            sb.append("<td class=\"mp-col\" width=\"50%\" valign=\"top\" style=\"width:50%;padding:").append(i == 0 ? "0 8px 0 0" : "0 0 0 8px").append("\">")
                    .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\">");
            for (Block child : cols.get(i)) sb.append(simple(child, b, true, plain, html, text));
            sb.append("</table></td>");
        }
        return sb.append("</tr></table></td></tr>").toString();
    }

    /** Các khối dùng được cả ở cấp thư lẫn trong cột. {@code inColumn} đổi padding và bỏ lớp co theo điện thoại. */
    private String simple(Block block, CrmBrand b, boolean inColumn, Function<String, String> plain,
                          Function<String, String> html, StringBuilder text) {
        String pad = inColumn ? "0 0 12px" : "16px 40px 0";
        String pc = inColumn ? "" : "mp-pad ";
        String font = b.fontStack();
        switch (block.type()) {
            case "heading" -> {
                String value = plain.apply(nz(block.prop("text")));
                text.append(value).append("\n\n");
                int level = intOr(block.prop("level"), 2);
                String size = level == 1 ? "font-size:28px;line-height:36px" : level == 2 ? "font-size:22px;line-height:30px" : "font-size:18px;line-height:26px";
                return "<tr><td class=\"" + pc + "mp-h\" style=\"padding:" + pad + ";font-family:" + font + ";text-align:" + align(block) + "\">"
                        + "<h" + (level + 1) + " class=\"mp-h\" style=\"margin:0;" + size + ";font-weight:800;color:" + b.footerBg() + "\">"
                        + EmailLayout.esc(value) + "</h" + (level + 1) + "></td></tr>";
            }
            case "text" -> {
                String body = html.apply(layout.body(nz(block.prop("markdown")), CrmTemplateLayout.NEWSLETTER, b));
                text.append(EmailLayout.toPlainText(body)).append("\n\n");
                return "<tr><td class=\"" + pc + "mp-t\" style=\"padding:" + pad + ";font-family:" + font
                        + ";font-size:16px;line-height:26px;color:" + b.text() + "\">" + body + "</td></tr>";
            }
            case "image" -> {
                String alt = EmailLayout.esc(plain.apply(nz(block.prop("alt"))));
                int width = intOr(block.prop("width"), 100);
                String img = "<img src=\"" + CrmEmailLayout.attr(block.prop("url")) + "\" alt=\"" + alt + "\" width=\"" + (inColumn ? "100%" : String.valueOf(Math.round(5.2 * width)))
                        + "\" style=\"display:block;width:" + width + "%;max-width:100%;height:auto;border:0;border-radius:12px\">";
                if (block.prop("link") != null) img = "<a href=\"" + CrmEmailLayout.attr(block.prop("link")) + "\">" + img + "</a>";
                if (!alt.isEmpty()) text.append("[").append(plain.apply(nz(block.prop("alt")))).append("]\n\n");
                return "<tr><td class=\"" + pc.trim() + "\" style=\"padding:" + pad + "\">" + img + "</td></tr>";
            }
            case "button" -> {
                String label = plain.apply(nz(block.prop("label")));
                text.append(label).append(": ").append(block.prop("url")).append("\n\n");
                return layout.buttonRow(b, label, block.prop("url"), align(block), pad);
            }
            case "divider" -> {
                return "<tr><td class=\"" + pc.trim() + "\" style=\"padding:" + (inColumn ? "0 0 12px" : "20px 40px 0")
                        + "\"><div style=\"border-top:1px solid #dce4ec;font-size:0;line-height:0\">&nbsp;</div></td></tr>";
            }
            case "spacer" -> {
                int h = intOr(block.prop("height"), 24);
                return "<tr><td style=\"height:" + h + "px;font-size:0;line-height:0\">&nbsp;</td></tr>";
            }
            default -> {
                return "";
            }
        }
    }

    private static String align(Block block) {
        return block.prop("align") == null ? "left" : block.prop("align");
    }

    private static int intOr(String v, int fallback) {
        try {
            return v == null ? fallback : Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
