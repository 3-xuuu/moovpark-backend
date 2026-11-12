package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest;
import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.PublicRegistrationRequest;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "EventRegistration", description = "Quan ly dang ky tham gia event")
public class EventRegistrationController {

    private static final String PUBLIC_ENDPOINT = "event_register";
    private static final java.time.Duration DUPLICATE_COOLDOWN = java.time.Duration.ofHours(24);

    private final EventRegistrationService registrationService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final PublicIntakeDeduplicationService deduplication;

    // --- PUBLIC ---

    @Operation(summary = "[PUBLIC] Visitor dang ky tham gia event")
    @PostMapping("/public/events/{eventId}/register")
    public ResponseEntity<?> submitRegistration(
            HttpServletRequest http,
            @PathVariable Integer eventId,
            @Valid @RequestBody PublicRegistrationRequest body) {
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquirePublicIntake(clientIp, PUBLIC_ENDPOINT)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(body.botToken(), PUBLIC_ENDPOINT, RequestOrigin.hostname(http), clientIp);

        // Cùng một người vừa đăng ký cùng sự kiện: trả thành công, không thêm đăng ký và không báo lại cho staff.
        String email = body.customerEmail() == null ? "" : body.customerEmail().trim().toLowerCase(java.util.Locale.ROOT);
        String phone = body.customerPhone() == null ? "" : body.customerPhone().replaceAll("[^0-9]", "");
        var claim = deduplication.claim(PUBLIC_ENDPOINT, DUPLICATE_COOLDOWN, String.valueOf(eventId), email, phone,
                body.customerName().trim().toLowerCase(java.util.Locale.ROOT), String.valueOf(body.numberOfPeople()));
        if (!claim.accepted()) {
            return ResponseEntity.status(201).body(Map.of(
                    "status", "PENDING",
                    "message", "Registration received. We'll contact you shortly to confirm."));
        }

        EventRegistration registration = new EventRegistration();
        registration.setEventId(eventId); // eventId luôn lấy từ URL
        registration.setCustomerName(body.customerName());
        registration.setCustomerPhone(body.customerPhone());
        registration.setCustomerEmail(body.customerEmail());
        registration.setNumberOfPeople(body.numberOfPeople());
        registration.setNotes(body.notes());
        EventRegistration saved;
        try {
            saved = registrationService.submitRegistration(registration);
        } catch (RuntimeException saveFailure) {
            deduplication.release(claim);
            throw saveFailure;
        }
        // Tra ve 201 + DTO toi thieu (tranh leak data noi bo).
        return ResponseEntity.status(201).body(Map.of(
                "id", saved.getId(),
                "status", saved.getStatus(),
                "message", "Registration received. We'll contact you shortly to confirm."
        ));
    }

    // --- ADMIN ---

    /** @deprecated Use {@link #pagePartnerRegistrations}. */
    @Deprecated
    @Operation(summary = "[ADMIN-LEGACY] List unpaginated registrations")
    @GetMapping("/event-registrations/by-partner/{partnerId}/all")
    public ResponseEntity<?> getPartnerRegistrationsLegacy(
            @AuthenticationPrincipal User user,
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(registrationService.getPartnerRegistrations(user, partnerId, status));
    }

    @Operation(summary = "[ADMIN] Page partner registrations + search")
    @GetMapping("/event-registrations/by-partner/{partnerId}")
    public ResponseEntity<?> pagePartnerRegistrations(
            @AuthenticationPrincipal User user,
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(
                registrationService.pagePartnerRegistrations(user, partnerId, status, search, pageable));
    }

    @Operation(summary = "[ADMIN] List registrations cua 1 event")
    @GetMapping("/event-registrations/by-event/{eventId}")
    public ResponseEntity<?> getEventRegistrations(
            @AuthenticationPrincipal User user,
            @PathVariable Integer eventId) {
        return ResponseEntity.ok(registrationService.getEventRegistrations(user, eventId));
    }

    @Operation(summary = "[ADMIN] Approve registration → tang Event.currentBookings")
    @PostMapping("/event-registrations/{id}/approve")
    public ResponseEntity<?> approveRegistration(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody(required = false) ApproveRegistrationRequest request) {
        return ResponseEntity.ok(registrationService.approveRegistration(user, id,
                request != null ? request
                        : new ApproveRegistrationRequest(null, null, null, null, null, null, null, null, null, null, null, null)));
    }

    @Operation(summary = "[ADMIN] Reject registration voi ly do")
    @PostMapping("/event-registrations/{id}/reject")
    public ResponseEntity<?> rejectRegistration(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(registrationService.rejectRegistration(user, id, reason));
    }

    @Operation(summary = "[ADMIN] Cancel registration da CONFIRMED → giam counter")
    @PostMapping("/event-registrations/{id}/cancel")
    public ResponseEntity<?> cancelRegistration(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        return ResponseEntity.ok(registrationService.cancelRegistration(user, id));
    }

    /**
     * ROLE-AUDIT Đợt F1 (23/09/2026): hẹp còn owner-only — trước đây không có
     * {@code @PreAuthorize} riêng, dựa hoàn toàn vào URL-level
     * {@code GUEST_EVENT_ROUTES} (gồm cả RECEPTION). Hard-delete là hành động
     * phá huỷ dữ liệu, nặng hơn approve/reject/cancel mà RECEPTION vẫn gọi
     * được — chỉ chủ trường mới nên gọi. Status guard (CONFIRMED chặn) nằm ở
     * tầng service, xem {@link EventRegistrationService#deleteRegistration}.
     */
    @Operation(summary = "[ADMIN] Xoa registration (owner-only, khong ap dung cho CONFIRMED)")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @DeleteMapping("/event-registrations/{id}")
    public ResponseEntity<?> deleteRegistration(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        registrationService.deleteRegistration(user, id);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "[ADMIN] Gui lai email ve cho khach (CONFIRMED only)")
    @PostMapping("/event-registrations/{id}/resend-email")
    public ResponseEntity<Void> resendEmail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        registrationService.resendTicketEmail(user, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[PUBLIC] Lay thong tin ve + QR theo ticketCode")
    @GetMapping("/public/event-tickets/{ticketCode}")
    public ResponseEntity<?> getPublicTicket(@PathVariable String ticketCode) {
        return ResponseEntity.ok(registrationService.getPublicTicket(ticketCode));
    }

}
