package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.crm.CrmWebhookService;
import com.moovpark.moovparkbackend.services.crm.SvixSignatureVerifier;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Webhook Resend → CRM email. Công khai (Resend gọi server-to-server, không có JWT), bảo mật bằng chữ ký Svix.
 *
 * <p>Thứ tự bắt buộc: kiểm chữ ký TRƯỚC khi parse body. Thiếu secret cấu hình thì từ chối mọi request —
 * không bao giờ "tạm chấp nhận không ký".</p>
 */
@RestController
@RequestMapping("/api/public/webhooks")
@RequiredArgsConstructor
@Tag(name = "CRM webhook", description = "Sự kiện thư từ Resend")
public class CrmWebhookController {

    /** Lệch quá 5 phút so với giờ máy chủ thì coi là replay. */
    private static final Duration TOLERANCE = Duration.ofMinutes(5);

    private final CrmWebhookService webhookService;

    @Value("${app.crm.mail.resend.webhook-secret:}")
    private String webhookSecret;

    @Operation(summary = "[PUBLIC] Webhook Resend — cần chữ ký Svix")
    @PostMapping("/resend")
    public ResponseEntity<Map<String, Object>> resend(
            @RequestHeader(value = "svix-id", required = false) String svixId,
            @RequestHeader(value = "svix-timestamp", required = false) String svixTimestamp,
            @RequestHeader(value = "svix-signature", required = false) String svixSignature,
            @RequestBody String rawBody) {

        if (!SvixSignatureVerifier.verify(svixId, svixTimestamp, svixSignature, rawBody,
                webhookSecret, TOLERANCE, Instant.now())) {
            throw new ForbiddenException("Invalid webhook signature.");
        }
        CrmWebhookService.Outcome outcome = webhookService.handle(svixId, rawBody);
        return ResponseEntity.ok(Map.of("success", true, "outcome", outcome.name()));
    }
}
