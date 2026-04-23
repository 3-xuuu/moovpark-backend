package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.CreateConsultationRequest;
import com.moovpark.moovparkbackend.dto.request.ConsultationRequests.UpdateConsultationStatusRequest;
import com.moovpark.moovparkbackend.dto.response.ConsultationResponses.ConsultationResponse;
import org.springframework.data.domain.Page;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.ConsultationService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Consultations", description = "Endpoints for booking visits and leads")
public class ConsultationController {

    private final ConsultationService consultationService;
    private final PartnerService partnerService;

    @Operation(summary = "Submit a consultation request (Book Now)")
    @PostMapping("/api/public/tenants/{slug}/consultations")
    public ResponseEntity<Void> submitConsultation(
            @PathVariable String slug,
            @Valid @RequestBody CreateConsultationRequest request) {
        consultationService.submitConsultation(slug, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get list of consultations for current partner")
    @GetMapping("/api/admin/consultations")
    public ResponseEntity<Page<ConsultationResponse>> getConsultations(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(consultationService.getConsultations(partnerId, page, size));
    }

    @Operation(summary = "Update consultation status")
    @PutMapping("/api/admin/consultations/{id}/status")
    public ResponseEntity<Void> updateStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateConsultationStatusRequest request) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        consultationService.updateConsultationStatus(id, partnerId, request);
        return ResponseEntity.ok().build();
    }
}
