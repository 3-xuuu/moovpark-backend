package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.LeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/**
 * Public lead intake — form/fanpage/Zalo đẩy phụ huynh tiềm năng vào phễu.
 *
 * <p>Đây là điểm public DUY NHẤT ghi vào {@code leads}, nên có ba lớp chặn:</p>
 * <ol>
 *   <li><b>Rate limit</b> theo (IP, tenant) — chặn flood.</li>
 *   <li><b>Honeypot</b> ở form web — bot điền mọi input nên tự lộ.</li>
 *   <li><b>HMAC</b> ở webhook fanpage/Zalo — bên gọi là server, không phải người,
 *       nên ký được bằng {@code partners.intake_token}.</li>
 * </ol>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Public Leads", description = "Lead intake công khai")
public class PublicLeadController {

    private static final String SIGNATURE_HEADER = "X-Moovpark-Signature";
    private static final String HMAC_ALGO = "HmacSHA256";

    private final LeadService service;
    private final LeadIntakeRateLimiter rateLimiter;
    private final PartnerRepository partnerRepository;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    /** Form công khai trên trang tenant. */
    @Operation(summary = "[PUBLIC] Gửi thông tin phụ huynh quan tâm → vào phễu")
    @PostMapping("/api/public/tenants/{slug}/leads")
    public ResponseEntity<Map<String, Object>> submit(
            HttpServletRequest http,
            @PathVariable String slug,
            @Valid @RequestBody PublicLeadRequest request) {

        guardRate(http, slug);

        // Honeypot: trả 200 y như thành công. Báo lỗi sẽ dạy bot biết field nào cần bỏ trống.
        if (request.website() != null && !request.website().isBlank()) {
            log.info("Lead intake honeypot tripped: tenant={} ip={}", slug, clientIp(http));
            return ResponseEntity.ok(Map.of("success", true));
        }

        service.submitPublic(slug, request);
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * Webhook server-to-server (fanpage / Zalo).
     *
     * <p>Nhận body THÔ để ký đúng byte đã truyền — parse rồi serialize lại sẽ đổi
     * thứ tự field/khoảng trắng và chữ ký không bao giờ khớp.</p>
     */
    @Operation(summary = "[PUBLIC] Webhook intake lead — cần chữ ký HMAC-SHA256")
    @PostMapping("/api/public/tenants/{slug}/leads/webhook")
    public ResponseEntity<Map<String, Object>> webhook(
            HttpServletRequest http,
            @PathVariable String slug,
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody String rawBody) throws Exception {

        guardRate(http, slug);

        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with slug " + slug));

        String secret = partner.getIntakeToken();
        if (secret == null || secret.isBlank()) {
            throw new ForbiddenException("Webhook intake is not enabled for this school.");
        }
        if (signature == null || !constantTimeEquals(signature, hmacHex(rawBody, secret))) {
            log.warn("Lead webhook bad signature: tenant={} ip={}", slug, clientIp(http));
            throw new ForbiddenException("Invalid webhook signature.");
        }

        PublicLeadRequest request = objectMapper.readValue(rawBody, PublicLeadRequest.class);
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                    violations.iterator().next().getMessage());
        }

        service.submitPublic(slug, request);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ─────────────────────────── Helpers ───────────────────────────

    private void guardRate(HttpServletRequest http, String slug) {
        if (!rateLimiter.tryAcquire(clientIp(http), slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
    }

    /** Sau reverse proxy, {@code getRemoteAddr()} là IP của proxy — lấy hop đầu của XFF. */
    private static String clientIp(HttpServletRequest http) {
        String xff = http.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return http.getRemoteAddr();
    }

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance(HMAC_ALGO);
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGO));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    /** So sánh không phụ thuộc thời gian — {@code equals()} thoát sớm và rò rỉ chữ ký qua timing. */
    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }
}
