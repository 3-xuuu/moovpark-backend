package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.integration.zalo.ZaloSignatureVerifier;
import com.moovpark.moovparkbackend.services.crm.CrmZaloInboundService;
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
 * Webhook Zalo OA → CRM. Công khai (Zalo gọi server-to-server, không có JWT), bảo mật bằng chữ ký {@code X-ZEvent-Signature}.
 *
 * <p>Thứ tự bắt buộc: kiểm chữ ký TRƯỚC khi xử lý. Tắt tính năng ({@code app.crm.zalo.enabled=false}) hoặc thiếu secret thì từ
 * chối mọi request. Mọi lỗi chữ ký trả cùng một thông báo 403, không lộ lý do nào trong các điều kiện bị trượt.</p>
 *
 * <p>CHƯA kiểm với Zalo thật (công thức chữ ký và dạng body lấy từ mã nguồn cộng đồng).</p>
 */
@RestController
@RequestMapping("/api/public/webhooks")
@RequiredArgsConstructor
@Tag(name = "CRM webhook", description = "Tin nhắn từ Zalo OA")
public class CrmZaloWebhookController {

    private static final Duration TOLERANCE = Duration.ofMinutes(5);

    private final CrmZaloInboundService inboundService;
    private final ObjectMapper objectMapper;

    @Value("${app.crm.zalo.enabled:false}")
    private boolean enabled;
    @Value("${app.crm.zalo.app-id:}")
    private String appId;
    @Value("${app.crm.zalo.oa-secret:}")
    private String oaSecret;

    @Operation(summary = "[PUBLIC] Webhook Zalo OA, cần chữ ký X-ZEvent-Signature")
    @PostMapping("/zalo")
    public ResponseEntity<Map<String, Object>> zalo(@RequestHeader(value = "X-ZEvent-Signature", required = false) String signature,
                                                    @RequestBody String rawBody) {
        JsonNode event = null;
        String timestamp = null;
        try {
            event = objectMapper.readTree(rawBody);
            timestamp = event.path("timestamp").asText(null);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) {
            // Body không phải JSON: chữ ký không thể đúng, rơi xuống từ chối bên dưới.
        }
        // Body còn phải của đúng ứng dụng: app_id khác nghĩa là webhook của ứng dụng khác gửi nhầm.
        boolean sameApp = event != null && appId.equals(event.path("app_id").asText(""));
        if (!enabled || !sameApp
                || !ZaloSignatureVerifier.verify(appId, oaSecret, rawBody, timestamp, signature, TOLERANCE, Instant.now())) {
            throw new ForbiddenException("Invalid webhook signature.");
        }
        CrmZaloInboundService.Outcome outcome = inboundService.handle(event);
        return ResponseEntity.ok(Map.of("success", true, "outcome", outcome.name()));
    }
}
