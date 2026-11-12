package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.CertificateResponses.CertificateVerification;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.CertificateService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Tra cứu chứng chỉ theo mã (docs/VONG_DOI_HOC_VIEN_PLAN.md L4). Không cần đăng nhập. Chỉ trả tên, khoá, ngày cấp và trung
 * tâm; mã không đoán được (12 ký tự) và mỗi IP bị giới hạn số lần thử để không dò mã hàng loạt.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Public certificate verification", description = "Verify a certificate by its code")
public class PublicCertificateController {

    private final CertificateService certificateService;
    private final LeadIntakeRateLimiter rateLimiter;

    @Operation(summary = "[PUBLIC] Verify a certificate by code (JSON)")
    @GetMapping("/api/public/certificates/verify/{code}")
    public CertificateVerification verify(HttpServletRequest http, @PathVariable String code) {
        throttle(http);
        return certificateService.verify(code);
    }

    /** Trang người quét QR mở ra: HTML tối giản, mọi giá trị đều escape. */
    @Operation(summary = "[PUBLIC] Verify a certificate by code (HTML page opened from the QR)")
    @GetMapping(value = "/api/public/certificates/verify/{code}/view", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> view(HttpServletRequest http, @PathVariable String code) {
        throttle(http);
        CertificateVerification v = certificateService.verify(code);
        StringBuilder body = new StringBuilder();
        if (v.valid()) {
            body.append("<h1 style=\"color:#15803d\">&#10003; Valid certificate</h1>")
                    .append(row("Name", v.recipientName())).append(row("Course", v.courseName()))
                    .append(row("Class", v.className()))
                    .append(row("Date", v.awardDate() == null ? null : v.awardDate().toString()))
                    .append(row("Issued by", v.issuer()));
        } else {
            body.append("<h1 style=\"color:#b91c1c\">Certificate not found</h1>")
                    .append("<p>This code does not match any certificate issued through Moovpark.</p>");
        }
        String html = "<!doctype html><html><head><meta charset=\"utf-8\"/><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"/>"
                + "<title>Certificate verification</title></head><body style=\"font-family:system-ui,sans-serif;max-width:520px;margin:40px auto;padding:0 16px\">"
                + body + "</body></html>";
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(html);
    }

    private static String row(String label, String value) {
        if (value == null || value.isBlank()) return "";
        return "<p><strong>" + label + ":</strong> " + HtmlUtils.htmlEscape(value) + "</p>";
    }

    private void throttle(HttpServletRequest http) {
        if (!rateLimiter.tryAcquireKeyed(clientIp(http), "certificate-verify")) {
            throw new RateLimitedException("Too many attempts. Please try again later.");
        }
    }

    private static String clientIp(HttpServletRequest http) {
        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].trim();
        return http.getRemoteAddr();
    }
}
