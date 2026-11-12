package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.integration.linkedin.LinkedInGatewayException;
import com.moovpark.moovparkbackend.integration.linkedin.LinkedInSignatureVerifier;
import com.moovpark.moovparkbackend.services.crm.CrmLinkedInLeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Webhook LinkedIn Lead Gen → CRM. Công khai; bảo mật bằng HMAC trên body thô ({@code X-LI-Signature}).
 *
 * <p>Không trả lý do xác thực cho người gọi. LinkedIn retry khi nhận non-2xx, nên lỗi tạm của API lấy lead trả 502 để lần sau
 * xử lý lại; payload thiếu id/email trả 200 IGNORED (retry cũng không sửa được dữ liệu).</p>
 */
@Slf4j
@RestController
@RequestMapping("/api/public/webhooks")
@RequiredArgsConstructor
@Tag(name = "CRM webhook", description = "Lead từ LinkedIn")
public class CrmLinkedInWebhookController {

    private final CrmLinkedInLeadService service;
    private final LinkedInSignatureVerifier verifier;
    private final ObjectMapper objectMapper;

    @Operation(summary = "Nhận lead LinkedIn")
    @PostMapping("/linkedin")
    public ResponseEntity<Map<String, Object>> receive(@RequestHeader(value = "X-LI-Signature", required = false) String signature,
                                                       @RequestBody String rawBody) {
        if (!service.enabled()) return ResponseEntity.ok(Map.of("success", true, "outcome", "IGNORED"));
        if (!verifier.verify(rawBody, signature)) {
            log.warn("[CRM-LINKEDIN] webhook bị từ chối: chữ ký không hợp lệ hoặc thiếu secret");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(rawBody);
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "outcome", "INVALID"));
        }
        try {
            var outcome = service.handle(payload);
            return ResponseEntity.ok(Map.of("success", true, "outcome", outcome.name()));
        } catch (LinkedInGatewayException ex) {
            // Chỉ lỗi tạm mới trả 502 để LinkedIn retry; token/quyền/URL sai thì retry cũng vô ích.
            if (ex.isRetryable()) {
                log.warn("[CRM-LINKEDIN] lỗi tạm khi lấy lead: {}", ex.getClass().getSimpleName());
                return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("success", false, "outcome", "RETRY"));
            }
            log.warn("[CRM-LINKEDIN] lỗi cấu hình/token: {}", ex.getClass().getSimpleName());
            return ResponseEntity.ok(Map.of("success", true, "outcome", "IGNORED"));
        } catch (BusinessException ex) {
            // Dữ liệu lead không dùng được (email sai/khách đã xoá...): retry không sửa được.
            return ResponseEntity.ok(Map.of("success", true, "outcome", "IGNORED"));
        } catch (RuntimeException ex) {
            // DB/khoá ngoài dự kiến: giữ retry của LinkedIn.
            log.warn("[CRM-LINKEDIN] xử lý lead lỗi: {}", ex.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("success", false, "outcome", "RETRY"));
        }
    }
}
