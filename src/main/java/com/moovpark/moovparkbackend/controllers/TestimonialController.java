package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.Testimonial;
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

    private final TestimonialService testimonialService;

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
            @PathVariable Integer partnerId,
            @RequestBody Testimonial review) {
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
