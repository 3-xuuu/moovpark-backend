package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiHandoffRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadResponse;
import com.moovpark.moovparkbackend.services.LeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * AiIntakeController — moovpark-ai-service gọi NGƯỢC về BE (plan AI_SERVICE §8 B2/B3).
 *
 * WHY dưới /api/public nhưng gate service-key (không HMAC per-tenant như webhook fanpage)?
 *   → Cùng lý do {@link AiContextController}: /api/public/** permitAll, server-to-server.
 *     Đã có service-key + partnerId tường minh trong body; HMAC per-tenant thừa vì
 *     caller là service của ta, không phải bên thứ ba.
 *
 * WHY không đi qua PublicLeadController.submit (form public)?
 *   → Form public dedupe/notify/rate-limit theo slug + honeypot cho browser. Luồng AI cần
 *     dedupe 7 ngày theo SĐT + gộp note, và không có browser để honeypot. Tách để hai
 *     luồng không kéo nhau.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/ai")
@Tag(name = "AI Intake", description = "Server-to-server intake from moovpark-ai-service")
public class AiIntakeController {

    private final LeadService leadService;

    @Value("${app.ai.service-key:}")
    private String serviceKey;

    @Operation(summary = "AI tool create_lead → lead source AI_CHAT (dedupe 7 ngày theo SĐT).")
    @PostMapping("/leads")
    public ResponseEntity<AiLeadResponse> createLead(
            @Valid @RequestBody AiLeadRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        verifyKey(key);
        return ResponseEntity.ok(leadService.submitFromAi(request));
    }

    @Operation(summary = "AI tool request_handoff → notif SALES + chủ trường.")
    @PostMapping("/handoff")
    public ResponseEntity<Map<String, Object>> handoff(
            @Valid @RequestBody AiHandoffRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        verifyKey(key);
        leadService.requestAiHandoff(request);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    /** Giống AiContextController: key blank ở dev = bỏ gate; prod bắt buộc khớp. */
    private void verifyKey(String key) {
        if (serviceKey != null && !serviceKey.isBlank() && !serviceKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid AI service key");
        }
    }
}
