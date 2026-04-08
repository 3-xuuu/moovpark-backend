package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.*;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.*;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.*;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * PartnerController — THIN controller, chỉ routing + HTTP status.
 * <p>
 * WHY: .NET legacy nhồi 4000+ dòng logic vào Controller.
 * Java tách 100% business logic sang Service layer, Controller chỉ làm 3 việc:
 * (1) nhận request, (2) gọi service, (3) trả response đúng HTTP status.
 * <p>
 * Exception handling được delegate hoàn toàn cho {@code GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/api/partners")
@RequiredArgsConstructor
@Tag(name = "Partners", description = "Partner and Center management")
public class PartnerController {

    private final PartnerService partnerService;
    private final StaffService staffService;
    private final RegistrationService registrationService;

    // ──────────────────── Registration ────────────────────

    @Operation(summary = "Self-register as Partner or Teacher")
    @PostMapping(value = "/register", consumes = "multipart/form-data")
    public ResponseEntity<RegistrationResult> register(
            @RequestPart("data") @Valid RegisterRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {

        var result = partnerService.register(new RegisterWithFileRequest(request, cvFile));
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @Operation(summary = "Admin creates a Partner account")
    @PostMapping("/accounts")
    public ResponseEntity<RegistrationResult> createAccount(@Valid @RequestBody RegisterRequest request) {
        var result = partnerService.createPartnerAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // ──────────────────── CRUD ────────────────────

    @Operation(summary = "Get partner by ID")
    @GetMapping("/{id}")
    public ResponseEntity<PartnerDetail> getById(@PathVariable Integer id) {
        return ResponseEntity.ok(partnerService.findById(id));
    }

    @Operation(summary = "Get partner by user ID")
    @GetMapping("/by-user/{userId}")
    public ResponseEntity<PartnerDetail> getByUserId(@PathVariable Integer userId) {
        return ResponseEntity.ok(partnerService.findByUserId(userId));
    }

    @Operation(summary = "Update partner profile with optional file uploads")
    @PatchMapping(value = "/{id}", consumes = "multipart/form-data")
    public ResponseEntity<PartnerDetail> updateProfile(
            @PathVariable Integer id,
            @RequestPart(value = "data", required = false) UpdateProfileRequest request,
            @RequestPart(value = "avatar", required = false) MultipartFile avatar,
            @RequestPart(value = "cover", required = false) MultipartFile cover,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(partnerService.updateProfile(id, request, avatar, cover, image));
    }

    @Operation(summary = "Check if partner profile is fully completed")
    @GetMapping("/{id}/profile-completed")
    public ResponseEntity<Boolean> isProfileCompleted(@PathVariable Integer id) {
        return ResponseEntity.ok(partnerService.isProfileCompleted(id));
    }

    // ──────────────────── Hierarchy ────────────────────

    @Operation(summary = "Center adds a sub-partner")
    @PostMapping("/{parentId}/sub-partners")
    public ResponseEntity<SubPartnerCreated> addSubPartner(
            @PathVariable Integer parentId,
            @Valid @RequestBody AddPartnerRequest request) {

        var result = partnerService.addSubPartner(request, parentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @Operation(summary = "Get child partners under a parent")
    @GetMapping("/{parentId}/sub-partners")
    public ResponseEntity<List<PartnerSummary>> getChildPartners(@PathVariable Integer parentId) {
        return ResponseEntity.ok(partnerService.findChildPartners(parentId));
    }

    @Operation(summary = "Get sibling partners under the same parent")
    @GetMapping("/siblings")
    public ResponseEntity<List<PartnerSummary>> getSiblings(
            @RequestParam Integer parentId,
            @RequestParam Integer excludeId) {
        return ResponseEntity.ok(partnerService.findSiblingPartners(parentId, excludeId));
    }

    // ──────────────────── Status ────────────────────

    @Operation(summary = "Update partner status")
    @PatchMapping("/{id}/status")
    public ResponseEntity<StatusUpdated> updateStatus(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateStatusRequest request) {
        return ResponseEntity.ok(partnerService.updateStatus(id, request.status()));
    }

    // ──────────────────── Query ────────────────────

    @Operation(summary = "List active non-trial partners")
    @GetMapping("/active")
    public ResponseEntity<List<PartnerSummary>> getActivePartners() {
        return ResponseEntity.ok(partnerService.findActiveNonTrialPartners());
    }

    // ──────────────────── Staff (delegate to StaffService) ────────────────────

    @Operation(summary = "Get staff list for partner, optionally filter by role")
    @GetMapping("/{partnerId}/staff")
    public ResponseEntity<List<StaffSummary>> getStaff(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) StaffRole role) {
        var staff = role != null
                ? staffService.findByPartnerIdAndRole(partnerId, role)
                : staffService.findByPartnerId(partnerId);
        return ResponseEntity.ok(staff);
    }

    @Operation(summary = "Create a new staff member (Reception, Academic, Sales, Gate Scanner)")
    @PostMapping("/{partnerId}/staff")
    public ResponseEntity<StaffSummary> createStaff(
            @PathVariable Integer partnerId,
            @Valid @RequestBody CreateStaffRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffService.createStaff(request, partnerId));
    }

    @Operation(summary = "Update staff information")
    @PutMapping("/{partnerId}/staff/{staffId}")
    public ResponseEntity<StaffSummary> updateStaff(
            @PathVariable Integer partnerId,
            @PathVariable Integer staffId,
            @Valid @RequestBody UpdateStaffRequest request) {
        return ResponseEntity.ok(staffService.updateStaff(staffId, request, partnerId));
    }

    @Operation(summary = "Toggle staff active status")
    @PatchMapping("/{partnerId}/staff/{staffId}/toggle-status")
    public ResponseEntity<Boolean> toggleStaff(
            @PathVariable Integer partnerId,
            @PathVariable Integer staffId) {
        return ResponseEntity.ok(staffService.toggleStatus(staffId, partnerId));
    }

    // ──────────────────── Registration Requests (delegate to RegistrationService) ────────────────────

    @Operation(summary = "Get registration requests for partner")
    @GetMapping("/{partnerId}/registration-requests")
    public ResponseEntity<?> getRegistrations(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(registrationService.getByPartner(partnerId));
    }

    @Operation(summary = "Approve a registration request")
    @PatchMapping("/{partnerId}/registration-requests/{requestId}/approve")
    public ResponseEntity<?> approveRegistration(
            @PathVariable Integer partnerId,
            @PathVariable Integer requestId) {
        registrationService.approve(requestId, partnerId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Reject a registration request")
    @PatchMapping("/{partnerId}/registration-requests/{requestId}/reject")
    public ResponseEntity<?> rejectRegistration(
            @PathVariable Integer partnerId,
            @PathVariable Integer requestId,
            @RequestParam(required = false) String reason) {
        registrationService.reject(requestId, partnerId, reason);
        return ResponseEntity.ok().build();
    }

}
