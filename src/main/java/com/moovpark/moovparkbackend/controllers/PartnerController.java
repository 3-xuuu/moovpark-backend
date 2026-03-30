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
 * PartnerController — quản lý Partner/Center.
 *
 * Mapping từ C#:
 *   PartnerApiController:
 *     POST /register             → POST /api/partners/register
 *     POST /Create-Account-Partner → POST /api/partners/create-account
 *
 *   PartnerController (web):
 *     AddPartner()               → POST /api/partners/add-under-center
 *     UpdateStatus()             → PUT  /api/partners/{id}/status
 *     ShareAccount()             → GET  /api/partners/siblings
 *     Wallet/Deposit/Withdraw    → POST /api/partners/wallet/*
 *     Transactions               → GET  /api/partners/wallet/transactions
 *
 *   MoovPassController.Dashboard → GET  /api/partners/dashboard
 *
 * WHY tách file upload (multipart) khỏi JSON endpoint:
 *   Spring không xử lý @RequestBody JSON + MultipartFile trong cùng 1 method tốt. 
 *   Dùng @RequestPart cho multipart/form-data requests.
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

    /**
     * POST /api/partners/register
     * Tương đương PartnerApiController.RegisterPartner() — self-registration (multipart/form-data)
     */
    @Operation(summary = "Self-register as Partner or Teacher")
    @PostMapping(value = "/register", consumes = "multipart/form-data")
    public ResponseEntity<?> register(
            @RequestPart("data") @Valid RegisterRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {

        String userType = request.userType().trim().toLowerCase();
        if (!userType.equals("partner") && !userType.equals("teacher")) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid user type."));
        }

        try {
            var result = partnerService.register(new RegisterWithFileRequest(request, cvFile));
            return ResponseEntity.ok(Map.of("success", true, "userId", result.userId(), "partnerId", result.partnerId()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Registration failed: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "An unexpected error occurred."));
        }
    }

    /**
     * POST /api/partners/create-account
     * Tương đương PartnerApiController.CreateAccountPartner() — admin tạo tài khoản Partner
     */
    @Operation(summary = "Admin creates a Partner account")
    @PostMapping("/create-account")
    public ResponseEntity<?> createAccount(@Valid @RequestBody RegisterRequest request) {
        try {
            var result = partnerService.createPartnerAccount(request);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "partnerId", result.partnerId(),
                    "userId", result.userId()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        } catch (Exception ex) {
            log.error("Create account failed: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of("success", false, "message", "An unexpected error occurred."));
        }
    }

    // ──────────────────── Center → Sub-Partner ────────────────────

    /**
     * POST /api/partners/center/add-partner
     * Tương đương PartnerController.AddPartner() — Center thêm partner con
     */
    @Operation(summary = "Center adds a sub-partner")
    @PostMapping("/center/add-partner")
    public ResponseEntity<?> addPartner(
            @Valid @RequestBody AddPartnerRequest request,
            @RequestParam Integer currentPartnerId) {
        try {
            var partner = partnerService.addPartnerUnderCenter(
                    request.email(), request.centerName(), request.phone(), currentPartnerId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Partner added successfully.",
                    "partnerId", partner.getId()
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * GET /api/partners/siblings?centerId=&excludeId=
     * Tương đương PartnerController.ShareAccount() — lấy danh sách partner anh em trong center
     */
    @Operation(summary = "Get sibling partners in same center")
    @GetMapping("/siblings")
    public ResponseEntity<?> getSiblings(@RequestParam Integer centerId,
                                          @RequestParam Integer excludeId) {
        return ResponseEntity.ok(partnerService.findSiblingPartners(centerId, excludeId));
    }

    // ──────────────────── Status Management ────────────────────

    /**
     * PUT /api/partners/{id}/status
     * Tương đương PartnerController.UpdateStatus()
     */
    @Operation(summary = "Update partner status")
    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Integer id,
                                          @Valid @RequestBody UpdateStatusRequest request) {
        try {
            PartnerStatus status = PartnerStatus.valueOf(request.status().toUpperCase());
            var updated = partnerService.updateStatus(id, status);
            return ResponseEntity.ok(Map.of("success", true, "data", updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", "Invalid status: " + request.status()));
        }
    }

    // ──────────────────── Wallet ────────────────────

    /**
     * GET /api/partners/{partnerId}/wallet
     * Lấy hoặc tạo ví của Partner
     */
    @Operation(summary = "Get partner wallet (creates if not exists)")
    @GetMapping("/{partnerId}/wallet")
    public ResponseEntity<?> getWallet(@PathVariable Integer partnerId) {
        var wallet = walletService.getOrCreate(partnerId);
        return ResponseEntity.ok(wallet);
    }

    /**
     * POST /api/partners/{partnerId}/wallet/deposit
     * Tương đương PartnerController.Deposit()
     */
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

    /**
     * POST /api/partners/{partnerId}/wallet/withdraw
     * Tương đương PartnerController.Withdraw()
     */
    @Operation(summary = "Withdraw from partner wallet")
    @PostMapping("/{partnerId}/wallet/withdraw")
    public ResponseEntity<?> withdraw(@PathVariable Integer partnerId,
                                      @RequestBody WalletOperationRequest request) {
        try {
            var wallet = walletService.withdraw(partnerId, request.amount(), request.description(), request.referenceId());
            return ResponseEntity.ok(Map.of("success", true, "balance", wallet.getBalance()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * POST /api/partners/{partnerId}/wallet/transfer
     * Tương đương PartnerController.Transfer()
     */
    @Operation(summary = "Transfer between partner wallets")
    @PostMapping("/{partnerId}/wallet/transfer")
    public ResponseEntity<?> transfer(@PathVariable Integer partnerId,
                                      @RequestBody TransferRequest request) {
        try {
            walletService.transfer(partnerId, request.recipientPartnerId(), request.amount(), request.description());
            return ResponseEntity.ok(Map.of("success", true, "message", "Transfer completed."));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * GET /api/partners/{partnerId}/wallet/transactions?filter=&type=&page=&size=
     * Tương đương PartnerController.Transactions() với .Skip().Take()
     */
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

    /**
     * GET /api/partners/{partnerId}/wallet/statistics
     * Tương đương PartnerController.Statistics()
     */
    @Operation(summary = "Get wallet statistics")
    @GetMapping("/{partnerId}/wallet/statistics")
    public ResponseEntity<?> getStatistics(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(walletService.getStatistics(partnerId));
    }

    // ──────────────────── Staff Management ────────────────────

    /**
     * GET /api/partners/{partnerId}/staff
     * Tương đương MoovPassController.Employees()
     */
    @Operation(summary = "Get staff list for partner")
    @GetMapping("/{partnerId}/staff")
    public ResponseEntity<?> getStaff(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(staffService.findByPartnerMoovPassId(partnerId));
    }

    /**
     * POST /api/partners/{partnerId}/staff
     * Tương đương MoovPassController.SaveStaff() — tạo staff mới
     */
    @Operation(summary = "Create a new staff member")
    @PostMapping("/{partnerId}/staff")
    public ResponseEntity<?> createStaff(@PathVariable Integer partnerId,
                                          @Valid @RequestBody CreateStaffRequest request) {
        try {
            var staff = staffService.createStaff(
                    request.fullName(), request.email(), request.phone(),
                    request.position(), partnerId, partnerId);
            return ResponseEntity.ok(Map.of("success", true, "message", "Employee information saved successfully!", "data", staff));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * PUT /api/partners/{partnerId}/staff/{staffId}
     * Tương đương MoovPassController.SaveStaff() — cập nhật staff
     */
    @Operation(summary = "Update staff information")
    @PutMapping("/{partnerId}/staff/{staffId}")
    public ResponseEntity<?> updateStaff(@PathVariable Integer partnerId,
                                          @PathVariable Integer staffId,
                                          @Valid @RequestBody UpdateStaffRequest request) {
        try {
            var staff = staffService.updateStaff(staffId, partnerId,
                    request.fullName(), request.email(), request.phone(),
                    request.position(), request.isActive());
            return ResponseEntity.ok(Map.of("success", true, "message", "Employee information saved successfully!", "data", staff));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * PUT /api/partners/{partnerId}/staff/{staffId}/toggle
     * Tương đương MoovPassController.ToggleStaffStatus()
     */
    @Operation(summary = "Toggle staff active status")
    @PutMapping("/{partnerId}/staff/{staffId}/toggle")
    public ResponseEntity<?> toggleStaff(@PathVariable Integer partnerId,
                                          @PathVariable Integer staffId) {
        try {
            boolean isActive = staffService.toggleStatus(staffId, partnerId);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", isActive ? "Staff has been activated." : "Staff has been deactivated."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Dashboard ────────────────────

    /**
     * GET /api/partners/{partnerId}/dashboard?fromDate=&toDate=&staffId=
     * Tương đương MoovPassController.GetDashboardData() + AuthController.GetDashboardData()
     */
    @Operation(summary = "Get MoovPass dashboard aggregated data")
    @GetMapping("/{partnerId}/dashboard")
    public ResponseEntity<?> getDashboard(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) LocalDateTime fromDate,
            @RequestParam(required = false) LocalDateTime toDate,
            @RequestParam(required = false) Integer staffId) {
        try {
            var data = dashboardService.getDashboardData(partnerId, fromDate, toDate, staffId);
            return ResponseEntity.ok(Map.of("success", true, "data", data));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    // ──────────────────── Registrations ────────────────────

    /**
     * GET /api/partners/{partnerId}/registrations
     * Danh sách đơn đăng ký của Partner
     */
    @Operation(summary = "Get registration requests for partner")
    @GetMapping("/{partnerId}/registrations")
    public ResponseEntity<?> getRegistrations(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(registrationService.getByPartner(partnerId));
    }

    /**
     * PUT /api/partners/{partnerId}/registrations/{requestId}/approve
     */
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

    /**
     * PUT /api/partners/{partnerId}/registrations/{requestId}/reject
     */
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

    // ──────────────────── Inner request records ────────────────────

    record WalletOperationRequest(BigDecimal amount, String description, String referenceId) {}
    record TransferRequest(Integer recipientPartnerId, BigDecimal amount, String description) {}
    record CreateStaffRequest(String fullName, String email, String phone, String position) {}
    record UpdateStaffRequest(String fullName, String email, String phone, String position, boolean isActive) {}
}
