package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.talent.TalentSavedSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Huỷ thư báo tin mới bằng một cú bấm: bảo mật = token HMAC ổn định theo từng tìm kiếm trong link thư. GET và POST cùng làm việc đó
 * (POST là đích của nút huỷ một chạm RFC 8058); huỷ là idempotent và bật lại được trong tài khoản, nên bộ quét link của hộp thư
 * mở GET cũng không gây hại. Mọi token (đúng, sai, lạ) trả đúng một câu trả lời nên không dò được token nào tồn tại.
 */
@RestController
@RequestMapping("/api/public/talent/alerts/unsubscribe")
@RequiredArgsConstructor
@Tag(name = "Talent alerts (public)", description = "Huỷ thư báo tin mới bằng token")
public class PublicTalentAlertController {

    private static final String PAGE = "<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><meta name=\"robots\" content=\"noindex\">"
            + "<title>Moov Network</title></head>"
            + "<body style=\"font-family:system-ui,sans-serif;max-width:480px;margin:15vh auto;padding:0 16px;color:#1f2937\">"
            + "<h1 style=\"font-size:20px\">Đã xử lý yêu cầu / Request processed</h1>"
            + "<p>Nếu liên kết còn hiệu lực, bạn sẽ không nhận thêm thư báo cho tìm kiếm này. "
            + "Bạn có thể quản lý thông báo trong tài khoản Moov Network.</p>"
            + "<p>If the link was still active, you will no longer receive alerts for this search. "
            + "You can manage alerts in your Moov Network account.</p></body></html>";

    private final TalentSavedSearchService service;
    private final LeadIntakeRateLimiter limiter;
    private final ClientIpResolver ips;

    @Operation(summary = "[PUBLIC] Huỷ thư báo tin mới (link trong thư)")
    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribeLink(HttpServletRequest http, @RequestParam("token") String token) {
        return unsubscribe(http, token);
    }

    @Operation(summary = "[PUBLIC] Huỷ thư báo tin mới (nút huỷ một chạm)")
    @PostMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> unsubscribeOneClick(HttpServletRequest http, @RequestParam("token") String token) {
        return unsubscribe(http, token);
    }

    private ResponseEntity<String> unsubscribe(HttpServletRequest http, String token) {
        if (!limiter.tryAcquireVerification(ips.resolve(http), "talent-alert-unsubscribe")) {
            throw new RateLimitedException("Too many requests.");
        }
        service.unsubscribe(token);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.TEXT_HTML).body(PAGE);
    }
}
