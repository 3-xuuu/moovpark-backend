package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.ReportVerification;
import com.moovpark.moovparkbackend.dto.response.PeriodReportResponses.VerifiedSignature;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.PeriodReportService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.time.format.DateTimeFormatter;

/** Public, rate-limited verification target encoded in report-card QR codes. */
@RestController
@RequiredArgsConstructor
public class PublicPeriodReportVerificationController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final PeriodReportService reportService;
    private final LeadIntakeRateLimiter rateLimiter;

    @GetMapping("/api/public/report-cards/verify/{code}")
    public ReportVerification verify(HttpServletRequest http, @PathVariable String code) {
        throttle(http);
        return reportService.verify(code);
    }

    @GetMapping(value = "/api/public/report-cards/verify/{code}/view", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> view(HttpServletRequest http, @PathVariable String code) {
        throttle(http);
        ReportVerification v = reportService.verify(code);
        StringBuilder body = new StringBuilder();
        if (v.valid()) {
            body.append("<h1 class=\"ok\">&#10003; Học bạ hợp lệ</h1>")
                    .append("<p class=\"muted\">Dữ liệu khớp dấu vân tay SHA-256 được lưu khi duyệt.</p>")
                    .append(row("Trung tâm", v.centerName())).append(row("Học viên", v.studentName()))
                    .append(row("Lớp", v.className())).append(row("Phiên bản", String.valueOf(v.revisionNo())))
                    .append(row("Phát hành", v.issuedAt() == null ? null : DATE_TIME.format(v.issuedAt())))
                    .append("<h2>Chuỗi xác nhận điện tử</h2>");
            for (VerifiedSignature s : v.signatures()) {
                body.append("<div class=\"sign\"><b>&#10003; ").append(escape(s.name())).append("</b><br/><span>")
                        .append(escape(role(s.role()))).append(" · ").append(escape(action(s.action(), s.approvalStep())))
                        .append(" · ").append(s.signedAt() == null ? "" : DATE_TIME.format(s.signedAt())).append("</span></div>");
            }
            body.append("<p class=\"hash\"><strong>SHA-256:</strong> ").append(escape(v.contentHash())).append("</p>");
        } else {
            body.append("<h1 class=\"bad\">Không xác minh được học bạ</h1>")
                    .append("<p>Mã không tồn tại hoặc dữ liệu không còn khớp dấu vân tay đã phát hành.</p>");
        }
        String html = "<!doctype html><html lang=\"vi\"><head><meta charset=\"utf-8\"/><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>"
                + "<title>Xác minh học bạ điện tử</title><style>body{font-family:system-ui,sans-serif;max-width:620px;margin:40px auto;padding:0 16px;color:#1f2937}.ok{color:#15803d}.bad{color:#b91c1c}.muted,.sign span{color:#64748b}.sign{border:1px solid #cbd5e1;border-radius:8px;padding:10px;margin:8px 0}.hash{overflow-wrap:anywhere;font-family:monospace}h2{font-size:18px;margin-top:24px}</style>"
                + "</head><body>" + body + "</body></html>";
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(html);
    }

    private static String row(String label, String value) {
        if (value == null || value.isBlank()) return "";
        return "<p><strong>" + label + ":</strong> " + escape(value) + "</p>";
    }

    private static String escape(String value) {
        return value == null ? "" : HtmlUtils.htmlEscape(value);
    }

    private static String role(String role) {
        return switch (role == null ? "" : role) {
            case "TEACHER" -> "Giáo viên";
            case "OWNER" -> "Chủ trung tâm";
            case "ACADEMIC" -> "Học vụ";
            default -> "Nhân sự";
        };
    }

    private static String action(String action, int step) {
        if ("SUBMIT".equals(action)) return "Đã nộp và ký";
        return "Đã duyệt và ký" + (step > 0 ? " · bước " + step : "");
    }

    private void throttle(HttpServletRequest http) {
        if (!rateLimiter.tryAcquireVerification(clientIp(http), "report-card")) {
            throw new RateLimitedException("Too many attempts. Please try again later.");
        }
    }

    private static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return http.getRemoteAddr();
    }
}
