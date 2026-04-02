package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.services.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * PartnerController — Management for all Partner levels (Center/Branch).
 */
@RestController
@RequestMapping("/api/partners")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Partners", description = "Partner and Center management")
public class PartnerController {

    private final PartnerService partnerService;
    private final WalletService walletService;
    private final StaffService staffService;
    private final DashboardService dashboardService;
    private final RegistrationService registrationService;

    // ──────────────────── Registration ────────────────────

    @Operation(summary = "Self-register as Partner or Teacher")
    @PostMapping(value = "/register", consumes = "multipart/form-data")
    public ResponseEntity<?> register(
            @RequestPart("data") @Valid RegisterRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {

        String userType = request.userType().trim().toLowerCase();
        if (!userType.equals("partner") && !userType.equals("teacher") && !userType.equals("center")) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid user type."));
        }

        try {
            var result = partnerService.register(new RegisterWithFileRequest(request, cvFile));
            return ResponseEntity.ok(Map.of("success", true, "userId", result.userId(), "partnerId", result.partnerId()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Registration failed: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "Registration failed."));
        }
    }

    @Operation(summary = "Admin creates a Partner account")
    @PostMapping("/create-account")
    public ResponseEntity<?> createAccount(@Valid @RequestBody RegisterRequest request) {
        try {
            var result = partnerService.createPartnerAccount(request);
            return ResponseEntity.ok(Map.of("success", true, "partnerId", result.partnerId(), "userId", result.userId()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Hierarchy Management ────────────────────

    @Operation(summary = "Center adds a sub-partner")
    @PostMapping("/center/add-partner")
    public ResponseEntity<?> addPartner(
            @Valid @RequestBody AddPartnerRequest request,
            @RequestParam Integer currentPartnerId) {
        try {
            var partner = partnerService.addSubPartner(
                    request.email(), request.name(), request.phone(), currentPartnerId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Sub-partner added successfully.",
                    "partnerId", partner.getId()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Get sibling partners under the same parent")
    @GetMapping("/siblings")
    public ResponseEntity<?> getSiblings(@RequestParam Integer parentId,
                                          @RequestParam Integer excludeId) {
        return ResponseEntity.ok(partnerService.findSiblingPartners(parentId, excludeId));
    }

    // ──────────────────── Status Management ────────────────────

    @Operation(summary = "Update partner status")
    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Integer id,
                                          @Valid @RequestBody UpdateStatusRequest request) {
        try {
            PartnerStatus status = PartnerStatus.valueOf(request.status().toUpperCase());
            var updated = partnerService.updateStatus(id, status);
            return ResponseEntity.ok(Map.of("success", true, "data", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid status."));
        }
    }

    // ──────────────────── Wallet ────────────────────

    @Operation(summary = "Get partner wallet")
    @GetMapping("/{partnerId}/wallet")
    public ResponseEntity<?> getWallet(@PathVariable Integer partnerId) {
        var wallet = walletService.getOrCreate(partnerId);
        return ResponseEntity.ok(wallet);
    }

    @Operation(summary = "Deposit to partner wallet")
    @PostMapping("/{partnerId}/wallet/deposit")
    public ResponseEntity<?> deposit(@PathVariable Integer partnerId,
                                     @RequestBody WalletOperationRequest request) {
        try {
            var wallet = walletService.deposit(partnerId, request.amount(), request.description(), request.referenceId());
            return ResponseEntity.ok(Map.of("success", true, "balance", wallet.getBalance()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Withdraw from partner wallet")
    @PostMapping("/{partnerId}/wallet/withdraw")
    public ResponseEntity<?> withdraw(@PathVariable Integer partnerId,
                                      @RequestBody WalletOperationRequest request) {
        try {
            var wallet = walletService.withdraw(partnerId, request.amount(), request.description(), request.referenceId());
            return ResponseEntity.ok(Map.of("success", true, "balance", wallet.getBalance()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Transfer between partner wallets")
    @PostMapping("/{partnerId}/wallet/transfer")
    public ResponseEntity<?> transfer(@PathVariable Integer partnerId,
                                      @RequestBody TransferRequest request) {
        try {
            walletService.transfer(partnerId, request.recipientPartnerId(), request.amount(), request.description());
            return ResponseEntity.ok(Map.of("success", true, "message", "Transfer completed."));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Get paginated wallet transactions")
    @GetMapping("/{partnerId}/wallet/transactions")
    public ResponseEntity<?> getTransactions(
            @PathVariable Integer partnerId,
            @RequestParam(defaultValue = "all") String filter,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<?> txPage = walletService.getTransactions(partnerId, filter, type, page, size);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "data", txPage.getContent(),
                "totalPages", txPage.getTotalPages(),
                "totalElements", txPage.getTotalElements(),
                "currentPage", page
        ));
    }

    @Operation(summary = "Get wallet statistics")
    @GetMapping("/{partnerId}/wallet/statistics")
    public ResponseEntity<?> getStatistics(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(walletService.getStatistics(partnerId));
    }

    // ──────────────────── Staff Management ────────────────────

    @Operation(summary = "Get staff list for partner")
    @GetMapping("/{partnerId}/staff")
    public ResponseEntity<?> getStaff(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(staffService.findByPartnerId(partnerId));
    }

    @Operation(summary = "Create a new staff member")
    @PostMapping("/{partnerId}/staff")
    public ResponseEntity<?> createStaff(@PathVariable Integer partnerId,
                                          @Valid @RequestBody CreateStaffRequest request) {
        try {
            var staff = staffService.createStaff(
                    request.fullName(), request.email(), request.phone(),
                    request.position(), partnerId);
            return ResponseEntity.ok(Map.of("success", true, "data", staff));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Update staff information")
    @PutMapping("/{partnerId}/staff/{staffId}")
    public ResponseEntity<?> updateStaff(@PathVariable Integer partnerId,
                                          @PathVariable Integer staffId,
                                          @Valid @RequestBody UpdateStaffRequest request) {
        try {
            var staff = staffService.updateStaff(staffId, partnerId,
                    request.fullName(), request.email(), request.phone(),
                    request.position(), request.isActive());
            return ResponseEntity.ok(Map.of("success", true, "data", staff));
        } catch (Exception ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Toggle staff active status")
    @PutMapping("/{partnerId}/staff/{staffId}/toggle")
    public ResponseEntity<?> toggleStaff(@PathVariable Integer partnerId,
                                          @PathVariable Integer staffId) {
        try {
            boolean isActive = staffService.toggleStatus(staffId, partnerId);
            return ResponseEntity.ok(Map.of("success", true, "isActive", isActive));
        } catch (Exception ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Dashboard & Registrations ────────────────────

    @Operation(summary = "Get partner dashboard statistics")
    @GetMapping("/{partnerId}/dashboard")
    public ResponseEntity<?> getDashboard(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) LocalDateTime fromDate,
            @RequestParam(required = false) LocalDateTime toDate,
            @RequestParam(required = false) Integer staffId) {
        return ResponseEntity.ok(dashboardService.getDashboardData(partnerId, fromDate, toDate, staffId));
    }

    @Operation(summary = "Get registration requests for partner")
    @GetMapping("/{partnerId}/registrations")
    public ResponseEntity<?> getRegistrations(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(registrationService.getByPartner(partnerId));
    }

    @Operation(summary = "Approve a registration request")
    @PutMapping("/{partnerId}/registrations/{requestId}/approve")
    public ResponseEntity<?> approveRegistration(@PathVariable Integer partnerId,
                                                  @PathVariable Integer requestId) {
        try {
            var result = registrationService.approve(requestId, partnerId);
            return ResponseEntity.ok(Map.of("success", true, "data", result));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Reject a registration request")
    @PutMapping("/{partnerId}/registrations/{requestId}/reject")
    public ResponseEntity<?> rejectRegistration(@PathVariable Integer partnerId,
                                                 @PathVariable Integer requestId,
                                                 @RequestParam(required = false) String reason) {
        try {
            var result = registrationService.reject(requestId, partnerId, reason);
            return ResponseEntity.ok(Map.of("success", true, "data", result));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    record WalletOperationRequest(BigDecimal amount, String description, String referenceId) {}
    record TransferRequest(Integer recipientPartnerId, BigDecimal amount, String description) {}
    record CreateStaffRequest(String fullName, String email, String phone, String position) {}
    record UpdateStaffRequest(String fullName, String email, String phone, String position, boolean isActive) {}
}
