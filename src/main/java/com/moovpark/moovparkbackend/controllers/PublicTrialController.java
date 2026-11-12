package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AdmissionRequests.PublicTrialBookingRequest;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.PublicTrialBookingResult;
import com.moovpark.moovparkbackend.dto.response.AdmissionResponses.TrialSlot;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
import com.moovpark.moovparkbackend.services.TrialService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Đặt học thử công khai (website của trung tâm, chat AI) — docs/VONG_DOI_HOC_VIEN_PLAN.md L3. Không cần đăng nhập. Chỉ lộ buổi
 * của lớp bật học thử, không lộ tên học viên; đặt chỗ đi qua cùng hạn mức tạo lead (honeypot + rate limit theo IP và trung tâm).
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "Public trial classes", description = "Public trial slots and booking")
public class PublicTrialController {

    private static final String BOT_ACTION = "trial_booking";

    private final TrialService trialService;
    private final PublicWebsitePolicy publicWebsitePolicy;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;

    @Operation(summary = "[PUBLIC] Sessions of a school that accept a trial student")
    @GetMapping("/api/public/tenants/{slug}/trial-slots")
    public List<TrialSlot> slots(@PathVariable String slug, @RequestParam(required = false) Integer courseId) {
        Partner root = publicWebsitePolicy.requireOpenPublicSite(slug);
        return trialService.slots(root.getId(), null, courseId);
    }

    @Operation(summary = "[PUBLIC] Book a trial session; a lead is created for the school to follow up")
    @PostMapping("/api/public/tenants/{slug}/trial-bookings")
    public ResponseEntity<?> book(HttpServletRequest http, @PathVariable String slug,
                                  @Valid @RequestBody PublicTrialBookingRequest request) {
        // Honeypot trước rate limit, cùng lý do với form lead: bot tự lộ thì không cần tính vào hạn mức của IP đó.
        if (request.website() != null && !request.website().isBlank()) {
            log.info("Trial booking honeypot tripped: tenant={} ip={}", slug, ipResolver.resolve(http));
            return ResponseEntity.ok(Map.of("success", true));
        }
        if (!rateLimiter.tryAcquireForm(ipResolver.resolve(http), slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        // Xác minh TRƯỚC khi giữ chỗ: không có bằng chứng người thật thì không đụng tới số ghế.
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), ipResolver.resolve(http));
        if (!rateLimiter.tryAcquireTenantTotal(slug)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        PublicTrialBookingResult result = trialService.bookPublic(slug, request);
        return ResponseEntity.ok(result);
    }

}
