package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.integration.whatsapp.WhatsAppSignatureVerifier;
import com.moovpark.moovparkbackend.services.crm.CrmWhatsAppInboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Webhook WhatsApp Cloud API → CRM. Công khai (Meta gọi server-to-server, không có JWT), bảo mật bằng
 * {@code X-Hub-Signature-256} trên nguyên body thô.
 *
 * <p>Thứ tự bắt buộc: kiểm chữ ký TRƯỚC khi xử lý. Tắt tính năng hoặc thiếu app secret thì không xử lý request nào. Meta cần
 * GET trả đúng {@code hub.challenge} để lưu webhook URL.</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/public/webhooks")
@RequiredArgsConstructor
@Tag(name = "CRM webhook", description = "Tin nhắn từ WhatsApp Cloud API")
public class CrmWhatsAppWebhookController {

    private final CrmWhatsAppInboundService inboundService;
    private final WhatsAppSignatureVerifier signatureVerifier;
    private final ObjectMapper objectMapper;

    @Value("${app.crm.whatsapp.enabled:false}")
    private boolean enabled;
    @Value("${app.crm.whatsapp.verify-token:}")
    private String verifyToken;

    /** Meta xác minh webhook URL: trả lại đúng challenge khi mode=subscribe và verify token khớp. */
    @Operation(summary = "Xác minh webhook WhatsApp với Meta")
    @GetMapping("/whatsapp")
    public ResponseEntity<String> verify(@RequestParam("hub.mode") String mode,
                                         @RequestParam("hub.verify_token") String token,
                                         @RequestParam("hub.challenge") String challenge) {
        if (!enabled || verifyToken == null || verifyToken.isBlank()
                || !"subscribe".equals(mode) || !verifyToken.equals(token)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(challenge);
    }

    @Operation(summary = "Nhận tin WhatsApp và trạng thái gửi từ Meta")
    @PostMapping("/whatsapp")
    public ResponseEntity<Map<String, Object>> receive(@RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
                                                       @RequestBody String rawBody) {
        if (!enabled) return ResponseEntity.ok(Map.of("success", true, "outcome", "IGNORED"));
        if (!signatureVerifier.verify(rawBody, signature)) {
            // Không trả lý do cho người gọi; chỉ ghi log phía máy chủ (không ghi chữ ký hay nội dung tin).
            log.warn("[CRM-WHATSAPP] webhook bị từ chối: chữ ký không hợp lệ hoặc thiếu app secret");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(rawBody);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "outcome", "INVALID"));
        }
        CrmWhatsAppInboundService.Outcome outcome = inboundService.handle(payload);
        return ResponseEntity.ok(Map.of("success", true, "outcome", outcome.name()));
    }
}
