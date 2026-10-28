package com.moovpark.moovparkbackend.services.crm;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * Lọc HTML của thư ĐẾN trước khi lưu và hiển thị. Thư do người lạ gửi nên coi là không tin cậy.
 *
 * <p>Chính sách (chặt hơn {@link Safelist#relaxed()}):</p>
 * <ul>
 *   <li>Bỏ mọi script, style, iframe, form, object và thuộc tính sự kiện ({@code onclick}...): Safelist không liệt kê thì bị xoá.</li>
 *   <li><b>Bỏ hẳn ảnh</b>: ảnh từ xa là pixel theo dõi (lộ việc ta đã mở thư, IP của nhân viên) và là cách đưa nội dung lừa đảo
 *       vào. Bản đầu chưa hiển thị ảnh/đính kèm; chỉ giữ chữ, định dạng cơ bản và link.</li>
 *   <li>Link chỉ http/https/mailto, luôn gắn {@code rel="noopener noreferrer nofollow"} và mở tab mới.</li>
 * </ul>
 */
@Component
public class InboundHtmlSanitizer {

    private static final int MAX_CHARS = 200_000;

    private final Safelist safelist = Safelist.relaxed()
            .removeTags("img")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer nofollow")
            .addEnforcedAttribute("a", "target", "_blank");

    /** @return HTML đã lọc, cắt ở 200.000 ký tự; chuỗi rỗng nếu đầu vào rỗng */
    public String sanitize(String html) {
        if (html == null || html.isBlank()) return "";
        String cut = html.length() <= MAX_CHARS ? html : html.substring(0, MAX_CHARS);
        // baseUri rỗng: link tương đối ("/x") không thành link tuyệt đối trỏ vào domain của ta.
        return Jsoup.clean(cut, "", safelist);
    }
}
