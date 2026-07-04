package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.services.AiContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * AiContextController — cung cấp gói kiến thức public theo partnerId cho Moov AI.
 *
 * WHY path dưới /api/public nhưng vẫn gate service-key?
 *   → Path /api/public/** đã permitAll ở Security (server-to-server, không JWT).
 *     Dữ liệu trả về CHỈ là public (như landing) nên không nhạy cảm hơn. Service-
 *     key là lớp chống scrape + để về sau siết/nới không đụng Security config.
 *
 * WHY key optional (blank = bỏ qua)?
 *   → Chưa cấu hình APP_AI_SERVICE_KEY (dev/local) vẫn gọi được để test. Khi set
 *     key ở prod thì bắt buộc khớp header X-AI-Service-Key, sai → 401.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "AI Context", description = "Public knowledge bundle per tenant for Moov AI")
public class AiContextController {

    private final AiContextService aiContextService;

    @Value("${app.ai.service-key:}")
    private String serviceKey;

    @Operation(summary = "Get public AI knowledge bundle for a tenant (programs, teachers, FAQ). "
            + "Gated by X-AI-Service-Key when configured. Localized theo ?lang= hoặc country partner.")
    @GetMapping("/api/public/ai-context/{partnerId}")
    public ResponseEntity<AiContextResponse> getContext(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {

        // Chỉ enforce khi key đã cấu hình → tránh vỡ dev/local chưa set env.
        if (serviceKey != null && !serviceKey.isBlank() && !serviceKey.equals(key)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid AI service key");
        }

        return ResponseEntity.ok(aiContextService.getContext(partnerId, lang));
    }
}
