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
 * Huỷ đăng ký nhận thư chiến dịch — công khai, bảo mật bằng token ký trong link.
 *
 * <p>WHY GET chỉ hiện trang xác nhận, còn POST mới huỷ thật: nhiều phần mềm diệt virus và hộp thư tự mở mọi link
 * trong thư để quét; nếu GET huỷ luôn thì khách bị huỷ đăng ký mà không biết. POST cũng chính là cách nút huỷ một chạm
 * của Gmail/Yahoo gọi (RFC 8058, header {@code List-Unsubscribe-Post}).</p>
 *
 * <p>Token sai trả cùng một câu trả lời cho mọi lý do (sai hình dạng, sai chữ ký, thiếu khoá), để không lộ
 * thông tin về hệ thống. Không bao giờ in email của khách ra trang.</p>
 */
@RestController
@RequestMapping("/api/public/crm/unsubscribe")
@RequiredArgsConstructor
@Tag(name = "CRM unsubscribe", description = "Huỷ đăng ký nhận thư chiến dịch")
public class CrmUnsubscribeController {

    private final UnsubscribeTokenService tokens;
    private final CrmContactService contactService;

    @Operation(summary = "[PUBLIC] Trang xác nhận huỷ đăng ký")
    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> confirmPage(@RequestParam("t") String token) {
        if (tokens.verify(token).isEmpty()) return invalid();
        String action = "?t=" + escape(token);
        return html(HttpStatus.OK, page(
                "Huỷ đăng ký nhận thư",
                "<p>Bạn muốn ngừng nhận thư giới thiệu từ MoovPark?<br>Do you want to stop receiving emails from MoovPark?</p>"
                        + "<form method=\"post\" action=\"" + action + "\">"
                        + "<button type=\"submit\" style=\"padding:10px 20px;font-size:16px;cursor:pointer\">"
                        + "Huỷ đăng ký / Unsubscribe</button></form>"));
    }

    @Operation(summary = "[PUBLIC] Huỷ đăng ký (cũng là đích của nút huỷ một chạm)")
    @PostMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribe(@RequestParam("t") String token) {
        var parsed = tokens.parse(token);
        if (parsed.isEmpty()) return invalid();
        contactService.unsubscribe(parsed.get().contactId(), parsed.get().campaignId(),
                parsed.get().sequenceEnrollmentId());
        return html(HttpStatus.OK, page(
                "Đã huỷ đăng ký",
                "<p>Bạn sẽ không nhận thêm thư giới thiệu từ MoovPark.<br>"
                        + "You will no longer receive promotional emails from MoovPark.</p>"));
    }

    private ResponseEntity<String> invalid() {
        return html(HttpStatus.BAD_REQUEST, page("Liên kết không hợp lệ",
                "<p>Liên kết không hợp lệ hoặc đã hỏng.<br>This link is invalid.</p>"));
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status).contentType(MediaType.TEXT_HTML).body(body);
    }

    private static String page(String title, String content) {
        return "<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<meta name=\"robots\" content=\"noindex\"><title>" + title + "</title></head>"
                + "<body style=\"font-family:system-ui,sans-serif;max-width:480px;margin:15vh auto;padding:0 16px;color:#1f2937\">"
                + "<h1 style=\"font-size:20px\">" + title + "</h1>" + content + "</body></html>";
    }

    /** Token là base64url + dấu chấm nên vốn an toàn; vẫn escape để không phụ thuộc vào giả định đó. */
    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
