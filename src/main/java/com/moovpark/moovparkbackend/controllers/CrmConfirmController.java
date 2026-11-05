package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import com.moovpark.moovparkbackend.services.crm.UnsubscribeTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Xác nhận đồng ý nhận bản tin (double opt-in) — công khai, bảo mật bằng token ký trong link của email xác nhận.
 *
 * <p>Cùng nguyên tắc với {@link CrmUnsubscribeController}: GET chỉ hiện trang có nút, POST mới ghi đồng ý. WHY: phần mềm diệt
 * virus và hộp thư tự mở mọi link để quét; nếu GET ghi đồng ý thì một máy quét cũng "xác nhận" thay khách, và việc xác nhận
 * mất đúng ý nghĩa là bằng chứng một người thật kiểm soát hộp thư.</p>
 *
 * <p>Mọi lỗi token (sai, hết hạn, loại khác) trả cùng một câu trả lời; không in email của khách ra trang.</p>
 */
@RestController
@RequestMapping("/api/public/crm/confirm-newsletter")
@RequiredArgsConstructor
@Tag(name = "CRM consent", description = "Xác nhận đồng ý nhận bản tin")
public class CrmConfirmController {

    private final UnsubscribeTokenService tokens;
    private final CrmContactService contactService;

    @Operation(summary = "[PUBLIC] Trang xác nhận đồng ý nhận bản tin")
    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirmPage(@RequestParam("t") String token) {
        if (tokens.parseConfirm(token).isEmpty()) return invalid();
        return html(HttpStatus.OK, page("Xác nhận nhận tin / Confirm subscription",
                "<p>Bạn muốn nhận tin và ưu đãi từ MoovPark qua email?<br>Do you want to receive news and offers from MoovPark by email?</p>"
                        + "<form method=\"post\" action=\"?t=" + escape(token) + "\">"
                        + "<button type=\"submit\" style=\"padding:10px 20px;font-size:16px;cursor:pointer\">Xác nhận / Confirm</button></form>"));
    }

    @Operation(summary = "[PUBLIC] Xác nhận đồng ý nhận bản tin")
    @PostMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirm(@RequestParam("t") String token) {
        var claim = tokens.parseConfirm(token);
        if (claim.isEmpty()) return invalid();
        return switch (contactService.confirmFormOptIn(claim.get().contactId(), claim.get().emailFingerprint())) {
            case CONFIRMED, ALREADY -> html(HttpStatus.OK, page("Đã xác nhận / Confirmed",
                    "<p>Cảm ơn bạn. Bạn sẽ nhận tin và ưu đãi từ MoovPark. Có thể huỷ đăng ký bất cứ lúc nào trong thư.<br>"
                            + "Thank you. You will receive news and offers from MoovPark. You can unsubscribe at any time from any email.</p>"));
            // Đã rút lại đồng ý, bị chặn hoặc đã đổi email: trả "liên kết không còn dùng được" (400), không giải thích lý do.
            case NOT_ELIGIBLE -> invalid();
        };
    }

    private ResponseEntity<String> invalid() {
        return html(HttpStatus.BAD_REQUEST, page("Liên kết không hợp lệ",
                "<p>Liên kết không hợp lệ hoặc không còn dùng được.<br>This link is invalid or no longer usable.</p>"));
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        // Token nằm trong URL: không cho lưu cache và không gửi Referer đi nơi khác.
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML)
                .header("Cache-Control", "no-store").header("Referrer-Policy", "no-referrer").body(body);
    }

    private static String page(String title, String content) {
        return "<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<meta name=\"robots\" content=\"noindex\"><title>" + title + "</title></head>"
                + "<body style=\"font-family:system-ui,sans-serif;max-width:480px;margin:15vh auto;padding:0 16px;color:#1f2937\">"
                + "<h1 style=\"font-size:20px\">" + title + "</h1>" + content + "</body></html>";
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
