package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.EventRegistrationRequests.ApproveRegistrationRequest;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.services.EventRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "EventRegistration", description = "Quan ly dang ky tham gia event")
public class EventRegistrationController {

    private final EventRegistrationService registrationService;

    // --- PUBLIC ---

    @Operation(summary = "[PUBLIC] Visitor dang ky tham gia event")
    @PostMapping("/public/events/{eventId}/register")
    public ResponseEntity<?> submitRegistration(
            @PathVariable Integer eventId,
            @RequestBody EventRegistration body) {
        body.setEventId(eventId); // force eventId tu URL, ignore body
        EventRegistration saved = registrationService.submitRegistration(body);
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
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(registrationService.getPartnerRegistrations(partnerId, status));
    }

    @Operation(summary = "[ADMIN] Page partner registrations + search")
    @GetMapping("/event-registrations/by-partner/{partnerId}")
    public ResponseEntity<?> pagePartnerRegistrations(
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(
                registrationService.pagePartnerRegistrations(partnerId, status, search, pageable));
    }

    @Operation(summary = "[ADMIN] List registrations cua 1 event")
    @GetMapping("/event-registrations/by-event/{eventId}")
    public ResponseEntity<?> getEventRegistrations(@PathVariable Integer eventId) {
        return ResponseEntity.ok(registrationService.getEventRegistrations(eventId));
    }

    @Operation(summary = "[ADMIN] Approve registration → tang Event.currentBookings")
    @PostMapping("/event-registrations/{id}/approve")
    public ResponseEntity<?> approveRegistration(
            @PathVariable Integer id,
            @RequestBody(required = false) ApproveRegistrationRequest request) {
        return ResponseEntity.ok(registrationService.approveRegistration(id,
                request != null ? request : new ApproveRegistrationRequest(null, null, null, null, null)));
    }

    @Operation(summary = "[ADMIN] Reject registration voi ly do")
    @PostMapping("/event-registrations/{id}/reject")
    public ResponseEntity<?> rejectRegistration(
            @PathVariable Integer id,
            @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(registrationService.rejectRegistration(id, reason));
    }

    @Operation(summary = "[ADMIN] Cancel registration da CONFIRMED → giam counter")
    @PostMapping("/event-registrations/{id}/cancel")
    public ResponseEntity<?> cancelRegistration(@PathVariable Integer id) {
        return ResponseEntity.ok(registrationService.cancelRegistration(id));
    }

    @Operation(summary = "[ADMIN] Xoa registration")
    @DeleteMapping("/event-registrations/{id}")
    public ResponseEntity<?> deleteRegistration(@PathVariable Integer id) {
        registrationService.deleteRegistration(id);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "[ADMIN] Gui lai email ve cho khach (CONFIRMED only)")
    @PostMapping("/event-registrations/{id}/resend-email")
    public ResponseEntity<Void> resendEmail(@PathVariable Integer id) {
        registrationService.resendTicketEmail(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[PUBLIC] Lay thong tin ve + QR theo ticketCode")
    @GetMapping("/public/event-tickets/{ticketCode}")
    public ResponseEntity<?> getPublicTicket(@PathVariable String ticketCode) {
        return ResponseEntity.ok(registrationService.getPublicTicket(ticketCode));
    }
}
