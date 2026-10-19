package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.ConsentPurpose;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AppRegistrationController — Mobile app endpoint for parent class registration.
 * WHY tách: Parent đăng ký lớp học cho con từ app — khác workflow PartnerRegistrationController (web).
 */
@RestController
@RequestMapping("/api/app/registrations")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Registrations", description = "Parent registers student for class (mobile app)")
public class AppRegistrationController {

    private final RegistrationService registrationService;
    private final AppIdentityGuard identityGuard;
    private final com.moovpark.moovparkbackend.services.WinbackService winbackService;
    private final com.moovpark.moovparkbackend.services.ParentConsentService consentService;

    @Operation(summary = "Parent accepts a seat offered from the waitlist (WAITLISTED to approved, awaiting payment)")
    @PostMapping("/{id}/accept-offer")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Void> acceptOffer(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        registrationService.acceptSeatOffer(id, identityGuard.requireParent(user, null).getId());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Parent declines the offered seat or leaves the waitlist")
    @PostMapping("/{id}/decline-offer")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Void> declineOffer(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        registrationService.declineSeatOffer(id, identityGuard.requireParent(user, null).getId());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Parent registers student for a class")
    @PostMapping
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> registerClass(@Valid @RequestBody ClassRegistrationRequest request,
                                           @AuthenticationPrincipal User user) {
        try {
            var parent = identityGuard.requireParent(user, request.parentId());
            identityGuard.requireChild(parent, request.studentId());
            var registration = registrationService.registerClassAccepted(
                    request.studentId(), request.classId(), parent.getId(),
                    Boolean.TRUE.equals(request.termsAccepted()), request.termsVersion());
            // Chấp nhận điều khoản học vụ cũng là đồng ý xử lý dữ liệu để vận hành việc học (A13-01); hai mục đích còn lại tuỳ chọn.
            consentService.record(parent.getId(), ConsentPurpose.LEARNING_OPERATIONS, true, "APP", null, null);
            if (request.aiProcessingConsent() != null) {
                consentService.record(parent.getId(), ConsentPurpose.AI_PROCESSING, request.aiProcessingConsent(), "APP", null, null);
            }
            if (request.imagePublicationConsent() != null) {
                consentService.record(parent.getId(), ConsentPurpose.IMAGE_NAME_PUBLICATION, request.imagePublicationConsent(), "APP", null, null);
            }
            if (request.marketingConsent() != null) {
                winbackService.setConsent(parent.getId(), request.marketingConsent(), "APP");
            }
            return ResponseEntity.ok(Map.of("success", true, "data", registration));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Get the versioned academic terms that must be accepted for a class registration")
    @GetMapping("/terms")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<?> terms(@RequestParam Integer parentId, @RequestParam Integer studentId,
                                   @RequestParam Integer classId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        identityGuard.requireChild(parent, studentId);
        return ResponseEntity.ok(registrationService.registrationTerms(studentId, classId));
    }
}
