package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.moovpark.moovparkbackend.services.TestimonialService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * TestimonialController — REST endpoints cho danh gia khach hang.
 *
 * Naming: dung "testimonials" (so nhieu, kebab khong can vi 1 tu) — nhat quan
 * voi convention cua FaqController ("/faqs", "/public/faqs/{partnerId}").
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Testimonial", description = "Quan ly danh gia khach hang hien thi tren landing page")
public class TestimonialController {

    private static final String PUBLIC_ENDPOINT = "testimonial_submit";

    private final TestimonialService testimonialService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;

    /**
     * Review từ khách vãng lai. Không bind thẳng vào entity: visitor không được đặt isActive, source,
     * avatar... Rating và độ dài nội dung vẫn do service kiểm.
     */
    public record PublicReviewRequest(
            @NotBlank @Size(max = 255) String customerName,
            @Size(max = 255) String customerRole,
            Integer rating,
            @NotBlank @Size(max = 2000) String content,
            @Size(max = 255) String program,
            @Email @Size(max = 255) String customerEmail,
            /** Token xác minh người thật; không bao giờ lưu hay log. */
            @Size(max = 2048) String botToken
    ) {}

    // --- PUBLIC ENDPOINTS ---

    @Operation(summary = "[PUBLIC] Lay danh sach testimonials cua Partner (localized)")
    @GetMapping("/public/testimonials/{partnerId}")
    public ResponseEntity<?> getPublicTestimonials(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(testimonialService.getPublicTestimonials(partnerId, resolved));
    }

    @Operation(summary = "[PUBLIC] Visitor submit review (pending admin approval)")
    @PostMapping("/public/testimonials/{partnerId}/submit")
    public ResponseEntity<?> submitCustomerReview(
            HttpServletRequest http,
            @PathVariable Integer partnerId,
            @Valid @RequestBody PublicReviewRequest body) {
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquirePublicIntake(clientIp, PUBLIC_ENDPOINT)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(body.botToken(), PUBLIC_ENDPOINT, RequestOrigin.hostname(http), clientIp);

        Testimonial review = new Testimonial();
        review.setCustomerName(body.customerName());
        review.setCustomerRole(body.customerRole());
        review.setRating(body.rating());
        review.setContent(body.content());
        review.setProgram(body.program());
        review.setCustomerEmail(body.customerEmail());
        Testimonial saved = testimonialService.submitCustomerReview(partnerId, review);
        // Tra ve 201 + DTO toi thieu (khong leak email/customerName trong response
        // de tranh mirror lai content cho visitor — tuy chon, hien tai tra full).
        return ResponseEntity.status(201).body(saved);
    }

    // --- ADMIN ENDPOINTS ---

    @Operation(summary = "[ADMIN] Lay tat ca testimonials cua Partner")
    @GetMapping("/testimonials/by-partner/{partnerId}")
    public ResponseEntity<?> getAdminTestimonials(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(testimonialService.getAdminTestimonials(partnerId));
    }

    @Operation(summary = "[ADMIN] Tao testimonial moi")
    @PostMapping("/testimonials")
    public ResponseEntity<?> createTestimonial(@RequestBody Testimonial testimonial) {
        return ResponseEntity.ok(testimonialService.createTestimonial(testimonial));
    }

    @Operation(summary = "[ADMIN] Cap nhat testimonial")
    @PutMapping("/testimonials/{id}")
    public ResponseEntity<?> updateTestimonial(
            @PathVariable Integer id,
            @RequestBody Testimonial testimonial) {
        return ResponseEntity.ok(testimonialService.updateTestimonial(id, testimonial));
    }

    @Operation(summary = "[ADMIN] Xoa testimonial")
    @DeleteMapping("/testimonials/{id}")
    public ResponseEntity<?> deleteTestimonial(@PathVariable Integer id) {
        testimonialService.deleteTestimonial(id);
        return ResponseEntity.ok().build();
    }

}
