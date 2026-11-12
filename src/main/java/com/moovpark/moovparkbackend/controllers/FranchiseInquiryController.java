package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.dto.response.FranchiseInquiryResponses.FranchiseInquiryResponse;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.FranchiseInquiryService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Locale;

@RestController
@RequiredArgsConstructor
@Tag(name = "Franchise Inquiries", description = "Cơ hội nhượng quyền — lead capture")
public class FranchiseInquiryController {

    private static final String ENDPOINT = "franchise_inquiry";
    private static final Duration DUPLICATE_COOLDOWN = Duration.ofHours(24);

    private final FranchiseInquiryService service;
    private final PartnerService partnerService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final PublicIntakeDeduplicationService deduplication;

    @Operation(summary = "[PUBLIC] Gửi đăng ký quan tâm nhượng quyền")
    @PostMapping("/api/public/tenants/{slug}/franchise-inquiries")
    public ResponseEntity<java.util.Map<String, String>> submit(
            HttpServletRequest http,
            @PathVariable String slug,
            @Valid @RequestBody CreateFranchiseInquiryRequest request) {
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquirePublicIntake(clientIp, ENDPOINT)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(request.botToken(), ENDPOINT, RequestOrigin.hostname(http), clientIp);

        String email = request.email() == null ? "" : request.email().trim().toLowerCase(Locale.ROOT);
        String phone = request.phone().replaceAll("[^0-9]", "");
        var claim = deduplication.claim(ENDPOINT, DUPLICATE_COOLDOWN,
                slug.toLowerCase(Locale.ROOT), email, phone, request.name().trim());

        String guideUrl;
        if (!claim.accepted()) {
            // Cùng người vừa gửi: không thêm lead, nhưng vẫn mở khoá cẩm nang như lần đầu.
            guideUrl = service.guideUrl(slug);
        } else {
            try {
                guideUrl = service.submitInquiry(slug, request);
            } catch (RuntimeException saveFailure) {
                deduplication.release(claim);
                throw saveFailure;
            }
        }
        // guideUrl != null → mở khoá tải cẩm nang cho FE (đã bắt được lead).
        return ResponseEntity.ok(guideUrl != null
                ? java.util.Map.of("guideUrl", guideUrl)
                : java.util.Map.of());
    }

    @Operation(summary = "[ADMIN] Danh sách lead nhượng quyền của partner")
    @GetMapping("/api/admin/franchise-inquiries")
    public ResponseEntity<Page<FranchiseInquiryResponse>> list(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(service.getInquiries(partnerId, page, size));
    }

    @Operation(summary = "[ADMIN] Đổi trạng thái lead nhượng quyền")
    @PutMapping("/api/admin/franchise-inquiries/{id}/status")
    public ResponseEntity<Void> updateStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateFranchiseInquiryStatusRequest request) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        service.updateStatus(id, partnerId, request);
        return ResponseEntity.ok().build();
    }

}
