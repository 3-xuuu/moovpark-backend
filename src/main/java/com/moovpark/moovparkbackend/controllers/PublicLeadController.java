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
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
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
 * <p>Đây là điểm public DUY NHẤT ghi vào {@code leads}, nên có bốn lớp chặn:</p>
 * <ol>
 *   <li><b>Rate limit</b> theo (IP, tenant) — chặn flood.</li>
 *   <li><b>Honeypot</b> ở form web — bot điền mọi input nên tự lộ.</li>
 *   <li><b>Turnstile</b> sau rate-limit — xác minh người thật trước khi ghi lead.</li>
 *   <li><b>HMAC</b> ở webhook fanpage/Zalo — bên gọi là server, không phải người,
 *       nên ký được bằng {@code partners.intake_token}.</li>
 * </ol>
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Public Leads", description = "Lead intake công khai")
public class PublicLeadController {

    /** Nguồn chân lý ở {@link LeadService} — service dạy tenant đặt header nào. */
    private static final String SIGNATURE_HEADER = LeadService.SIGNATURE_HEADER;
    private static final String HMAC_ALGO = "HmacSHA256";
    private static final String BOT_ACTION = "tenant_lead";

    private final LeadService service;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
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

        // Honeypot TRƯỚC rate-limit. Một bot sau NAT văn phòng sẽ đốt sạch bucket của
        // IP đó và chặn luôn người thật cùng mạng; bot đã tự lộ rồi thì không cần tính
        // nó vào hạn mức. Vẫn trả 200 y như thành công — báo lỗi là dạy bot biết field
        // nào cần bỏ trống.
        if (request.website() != null && !request.website().isBlank()) {
            log.info("Lead intake honeypot tripped: tenant={} ip={}", slug, ipResolver.resolve(http));
            return ResponseEntity.ok(Map.of("success", true));
        }

        if (!rateLimiter.tryAcquireForm(ipResolver.resolve(http), slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }

        // Chỉ form web đi qua đây. Webhook ký HMAC ở method dưới không bao giờ cần token.
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), ipResolver.resolve(http));
        if (!rateLimiter.tryAcquireTenantTotal(slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }

        service.submitPublic(slug, request);
        return ResponseEntity.ok(Map.of("success", true));
    }

    /**
     * Webhook server-to-server (fanpage / Zalo).
     *
     * <p>Nhận body THÔ để ký đúng byte đã truyền — parse rồi serialize lại sẽ đổi
     * thứ tự field/khoảng trắng và chữ ký không bao giờ khớp.</p>
     *
     * <p><b>Thứ tự kiểm rất quan trọng.</b> Chữ ký xét TRƯỚC hạn mức lưu lượng: bên
     * gọi hợp lệ là một server đẩy theo cụm, và hạn mức 5-request-mỗi-IP dành cho
     * người dùng form sẽ giết webhook của một trường chạy quảng cáo tốt. Còn kẻ không
     * ký được thì bị chặn bằng bucket theo IP ngay trên đường thất bại, nên vẫn không
     * hammer được endpoint này.</p>
     */
    @Operation(summary = "[PUBLIC] Webhook intake lead — cần chữ ký HMAC-SHA256")
    @PostMapping("/api/public/tenants/{slug}/leads/webhook")
    public ResponseEntity<Map<String, Object>> webhook(
            HttpServletRequest http,
            @PathVariable String slug,
            @RequestHeader(value = SIGNATURE_HEADER, required = false) String signature,
            @RequestBody String rawBody) throws Exception {

        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found with slug " + slug));

        String secret = partner.getIntakeToken();
        if (secret == null || secret.isBlank()) {
            throw rejectUnsigned(http, slug, new ForbiddenException("Webhook intake is not enabled for this school."));
        }
        if (signature == null || !constantTimeEquals(signature, hmacHex(rawBody, secret))) {
            log.warn("Lead webhook bad signature: tenant={} ip={}", slug, ipResolver.resolve(http));
            throw rejectUnsigned(http, slug, new ForbiddenException("Invalid webhook signature."));
        }

        // Đã ký hợp lệ. Hạn mức còn lại chỉ để một tích hợp hỏng vòng lặp không kéo
        // sập hệ thống — khoá theo tenant, rộng hơn hẳn hạn mức của form.
        if (!rateLimiter.tryAcquireWebhook(slug)) {
            throw new RateLimitedException("Webhook rate limit exceeded for this school.");
        }

        PublicLeadRequest request = objectMapper.readValue(rawBody, PublicLeadRequest.class);
        var violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                    violations.iterator().next().getMessage());
        }

        service.submitFromWebhook(slug, request);
        return ResponseEntity.ok(Map.of("success", true));
    }

    // ─────────────────────────── Helpers ───────────────────────────

    /**
     * Một cú gọi webhook KHÔNG ký được. Tính nó vào bucket theo IP rồi ném.
     *
     * <p>Đây là thứ giữ cho việc "kiểm chữ ký trước hạn mức" không biến endpoint thành
     * bao cát: kẻ lạ chỉ hammer được đúng vài lần trước khi ăn 429. Bên gọi hợp lệ
     * không bao giờ đi qua đây nên không tốn gì.</p>
     *
     * @return chính exception truyền vào, để người gọi viết {@code throw rejectUnsigned(...)}
     *         và trình biên dịch thấy luồng kết thúc tại đó.
     */
    private RuntimeException rejectUnsigned(HttpServletRequest http, String slug, RuntimeException toThrow) {
        if (!rateLimiter.tryAcquireForm(ipResolver.resolve(http), slug)) {
            return new RateLimitedException("Too many failed webhook attempts. Please try again later.");
        }
        return toThrow;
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
