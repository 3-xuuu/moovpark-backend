package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.dto.request.StaffRequests.*;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.*;
import com.moovpark.moovparkbackend.dto.response.StaffResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.services.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/partners")
@RequiredArgsConstructor
@Tag(name = "Partners", description = "Partner and Center management")
public class PartnerController {

    private final PartnerService partnerService;
    private final StaffService staffService;
    private final RegistrationService registrationService;
    private final KeyConfigService keyConfigService;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository centerKeyConfigRepository;
    private final CallerContextService callerContextService;

    /**
     * Lightweight list zones thuoc root tenant cua caller — cho FE ZoneSelector.
     *
     * WHY tach endpoint rieng (vs reuse /api/partners full list)?
     *   -> ZoneSelector chi can {id, name} cho dropdown. Payload nho hon ~20x,
     *      cache duoc client-side cho cac form open lien tiep.
     *
     * Scope rules:
     *   - PARTNER (zone) caller: tra ve [{ id: this zone, name: this zone }]
     *     -> FE auto-pick, picker hidden.
     *   - Root caller (CENTER/COMPLEX/RECEPTION/SALES/ACADEMIC/ACCOUNTANT/HR/CASHIER): list all zones
     *     where parent_id = caller's root tenant id.
     */
    @Operation(summary = "List zones thuoc root tenant cua caller (cho ZoneSelector)")
    @GetMapping("/zones")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC', 'ACCOUNTANT', 'HR', 'CASHIER')")
    public ResponseEntity<List<ZoneOption>> listZones(
            @org.springframework.security.core.annotation.AuthenticationPrincipal
            com.moovpark.moovparkbackend.models.User user) {
        var partner = partnerService.findByUserId(user.getId());
        var self = partnerRepository.findById(partner.id()).orElseThrow();

        Integer rootTenantId;
        boolean isZoneCaller = self.getParentId() != null;
        if (isZoneCaller) {
            // Zone caller -> root = parent. Tra ve mot mot zone cua chinh ho.
            return ResponseEntity.ok(List.of(new ZoneOption(self.getId(), self.getName(), self.getOperatedBy())));
        }
        rootTenantId = self.getId();

        var zones = partnerRepository.findByParentId(rootTenantId).stream()
                .map(p -> new ZoneOption(p.getId(), p.getName(), p.getOperatedBy()))
                .toList();
        return ResponseEntity.ok(zones);
    }

    /**
     * @param operatedBy P4.4: bộ chọn khu đánh dấu đơn vị đối tác là "chỉ xem" — người ở root ghi
     *                   vào đó bị {@code OperatingUnitService.assertRootMayOperate} chặn (P4.3).
     */
    public record ZoneOption(Integer id, String name,
                             com.moovpark.moovparkbackend.models.enums.OperatedBy operatedBy) {}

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
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<RegistrationResult> createAccount(@Valid @RequestBody RegisterRequest request) {
        var result = partnerService.createPartnerAccount(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }


    @Operation(summary = "Get partner by ID")
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT','HR')")
    public ResponseEntity<PartnerDetail> getById(@PathVariable Integer id,
                                                 @AuthenticationPrincipal User user) {
        requireInScope(user, id);
        return ResponseEntity.ok(partnerService.findById(id));
    }

    @Operation(summary = "Get partner by user ID")
    @GetMapping("/by-user/{userId}")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT','HR')")
    public ResponseEntity<PartnerDetail> getByUserId(@PathVariable Integer userId,
                                                     @AuthenticationPrincipal User user) {
        if (!user.getId().equals(userId)) {
            throw new ForbiddenException("Users may only resolve their own tenant profile.");
        }
        return ResponseEntity.ok(partnerService.findByUserId(user.getId()));
    }

    @Operation(summary = "Update partner profile with optional file uploads")
    @PatchMapping(value = "/{id}", consumes = "multipart/form-data")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<PartnerDetail> updateProfile(
            @PathVariable Integer id,
            @RequestPart(value = "data", required = false) UpdateProfileRequest request,
            @RequestPart(value = "avatar", required = false) MultipartFile avatar,
            @RequestPart(value = "cover", required = false) MultipartFile cover,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        if (!context.isOwner() || !context.partnerId().equals(id)) {
            throw new ForbiddenException("Partner profiles may only be updated by their owner.");
        }
        return ResponseEntity.ok(partnerService.updateProfile(id, request, avatar, cover, image));
    }

    @Operation(summary = "Check if partner profile is fully completed")
    @GetMapping("/{id}/profile-completed")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    public ResponseEntity<Boolean> isProfileCompleted(@PathVariable Integer id,
                                                      @AuthenticationPrincipal User user) {
        requireInScope(user, id);
        return ResponseEntity.ok(partnerService.isProfileCompleted(id));
    }

    @Operation(summary = "Center adds a sub-partner")
    @PostMapping("/{parentId}/sub-partners")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<SubPartnerCreated> addSubPartner(
            @PathVariable Integer parentId,
            @Valid @RequestBody AddPartnerRequest request,
            @AuthenticationPrincipal User user) {

        requireRootOwner(user, parentId);

        var result = partnerService.addSubPartner(request, parentId);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @Operation(summary = "Get child partners under a parent")
    @GetMapping("/{parentId}/sub-partners")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT','HR')")
    public ResponseEntity<List<PartnerSummary>> getChildPartners(@PathVariable Integer parentId,
                                                                 @AuthenticationPrincipal User user) {
        requireInScope(user, parentId);
        return ResponseEntity.ok(partnerService.findChildPartners(parentId));
    }

    @Operation(summary = "Caller's OWN delegated capabilities — LIVE from DB (branch delegation)")
    @GetMapping("/me/capabilities")
    public ResponseEntity<List<String>> myCapabilities(@AuthenticationPrincipal User user) {
        // WHY live-fetch thay vì chỉ dựa claim JWT: claim mint lúc login → root cấp
        //   quyền xong, zone phải đăng nhập lại mới thấy. Đọc thẳng DB → chỉ cần F5.
        //   Root/staff/teacher không có partner-with-parent → trả rỗng (không bị gate).
        // ROLE-AUDIT P1-3: phạm vi của caller chỉ suy qua CallerContextService —
        //   partnerRepository.findById (không phải findByUserId) chỉ để lấy chi tiết caps
        //   SAU KHI đã biết chắc caller là chủ (owner), không phải để tự suy caller là ai.
        var context = callerContextService.resolve(user);
        List<String> caps = context.isOwner()
                ? partnerRepository.findById(context.partnerId())
                        .map(p -> p.getDelegatedCapabilities() == null
                                ? List.<String>of()
                                : p.getDelegatedCapabilities().stream().map(Enum::name).toList())
                        .orElseGet(List::of)
                : List.of();
        return ResponseEntity.ok(caps);
    }

    @Operation(summary = "Root sets delegated capabilities for a child branch/zone (branch delegation)")
    @PutMapping("/{parentId}/sub-partners/{zoneId}/capabilities")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<List<String>> updateDelegatedCapabilities(
            @PathVariable Integer parentId,
            @PathVariable Integer zoneId,
            @Valid @RequestBody UpdateDelegatedCapabilitiesRequest request,
            @AuthenticationPrincipal User user) {
        requireRootOwner(user, parentId);
        // Service guard quan he cha-con (existsByIdAndParentId) -> chan set cheo chuoi.
        return ResponseEntity.ok(
                partnerService.updateDelegatedCapabilities(parentId, zoneId, request.capabilities()));
    }

    @Operation(summary = "Root sets the internal commission rate for a child branch/zone (P3 §10)")
    @PatchMapping("/{parentId}/sub-partners/{zoneId}/commission")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> updateBranchCommission(
            @PathVariable Integer parentId,
            @PathVariable Integer zoneId,
            @Valid @RequestBody UpdateBranchCommissionRequest request,
            @AuthenticationPrincipal User user) {
        // WHY chi chu root (khong mo cho ke toan): day la dieu khoan hop dong, khong phai
        // so lieu ghi so. Ke toan chi XEM ket qua o trang Doi soat.
        requireRootOwner(user, parentId);
        partnerService.updateBranchCommission(parentId, zoneId, request.commissionPercent());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Root sets who operates a child branch/zone — ROOT or THIRD_PARTY (P4.2 §11.2)")
    @PatchMapping("/{parentId}/sub-partners/{zoneId}/operator")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> updateBranchOperator(
            @PathVariable Integer parentId,
            @PathVariable Integer zoneId,
            @Valid @RequestBody UpdateBranchOperatorRequest request,
            @AuthenticationPrincipal User user) {
        // WHY chỉ chủ root: người vận hành là điều khoản hợp đồng (nhượng quyền / cho thuê), và
        //   kéo theo công tắc nhân sự/lương của chi nhánh — cùng tầng quyết định với hoa hồng.
        requireRootOwner(user, parentId);
        partnerService.updateBranchOperator(parentId, zoneId, request.operatedBy());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Root sets geo coordinates for a child branch/zone (branch map)")
    @PatchMapping("/{parentId}/sub-partners/{zoneId}/geo")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<Void> updateBranchGeo(
            @PathVariable Integer parentId,
            @PathVariable Integer zoneId,
            @RequestBody UpdateBranchGeoRequest request,
            @AuthenticationPrincipal User user) {
        requireRootOwner(user, parentId);
        partnerService.updateBranchGeo(parentId, zoneId, request.latitude(), request.longitude(),
                request.mapAddress(), request.province(), request.district());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get sibling partners under the same parent")
    @GetMapping("/siblings")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACADEMIC','ACCOUNTANT','HR')")
    public ResponseEntity<List<PartnerSummary>> getSiblings(
            @RequestParam Integer parentId,
            @RequestParam Integer excludeId,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        if (!context.rootId().equals(parentId) || !callerContextService.ownsNode(context, excludeId)) {
            throw new ForbiddenException("Cannot list branches outside your tenant.");
        }
        return ResponseEntity.ok(partnerService.findSiblingPartners(parentId, excludeId));
    }


    @Operation(summary = "Update partner status")
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
    public ResponseEntity<StatusUpdated> updateStatus(
            @PathVariable Integer id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        if (!context.isRootOwner() || !callerContextService.ownsNode(context, id) || context.partnerId().equals(id)) {
            throw new ForbiddenException("Only a root owner may change a child branch status.");
        }
        return ResponseEntity.ok(partnerService.updateStatus(id, request.status()));
    }


    @Operation(summary = "List active non-trial partners")
    @GetMapping("/active")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<List<PartnerSummary>> getActivePartners() {
        return ResponseEntity.ok(partnerService.findActiveNonTrialPartners());
    }

    @Operation(summary = "Get staff list for partner, optionally filter by role")
    @GetMapping("/{partnerId}/staff")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'HR')")
    public ResponseEntity<List<StaffSummary>> getStaff(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) StaffRole role,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        var staff = role != null
                ? staffService.findByPartnerIdAndRole(partnerId, role)
                : staffService.findByPartnerId(partnerId);
        return ResponseEntity.ok(staff);
    }

    @Operation(summary = "Create a new staff member (Reception, Academic, Sales, Gate Scanner)")
    @PostMapping("/{partnerId}/staff")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'HR')")
    public ResponseEntity<StaffSummary> createStaff(
            @PathVariable Integer partnerId,
            @Valid @RequestBody CreateStaffRequest request,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffService.createStaff(request, partnerId, user));
    }

    @Operation(summary = "Update staff information")
    @PutMapping("/{partnerId}/staff/{staffId}")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'HR')")
    public ResponseEntity<StaffSummary> updateStaff(
            @PathVariable Integer partnerId,
            @PathVariable Integer staffId,
            @Valid @RequestBody UpdateStaffRequest request,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        return ResponseEntity.ok(staffService.updateStaff(staffId, request, partnerId, user));
    }

    @Operation(summary = "Toggle staff active status")
    @PatchMapping("/{partnerId}/staff/{staffId}/toggle-status")
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'HR')")
    public ResponseEntity<Boolean> toggleStaff(
            @PathVariable Integer partnerId,
            @PathVariable Integer staffId,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        return ResponseEntity.ok(staffService.toggleStatus(staffId, partnerId, user));
    }

    /**
     * TC-J-194: return a flat DTO instead of the JPA entity. Serializing the entity
     * triggered lazy-loading 500s (student/parent/class/partner graphs).
     */
    public record RegistrationRequestSummary(
            Integer id, Integer studentId, String studentName, Integer classId, String className,
            Integer parentId, String parentName, Integer partnerId, String status,
            java.time.LocalDateTime requestedAt, java.time.LocalDateTime paidAt,
            java.time.LocalDateTime confirmedAt, java.time.LocalDateTime processedAt,
            java.time.LocalDateTime holdExpiresAt, String note, String rejectedReason) {}

    @Operation(summary = "Get registration requests for partner")
    @GetMapping("/{partnerId}/registration-requests")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<List<RegistrationRequestSummary>> getRegistrations(@PathVariable Integer partnerId,
                                                                             @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        return ResponseEntity.ok(registrationService.getByPartner(partnerId).stream()
                .map(r -> new RegistrationRequestSummary(
                        r.getId(),
                        r.getStudentId(),
                        r.getStudent() == null ? null : r.getStudent().getFullName(),
                        r.getClassId(),
                        r.getClassEntity() == null ? null : r.getClassEntity().getClassName(),
                        r.getParentId(),
                        r.getParent() == null ? null : r.getParent().getFullName(),
                        r.getPartnerId(),
                        r.getStatus() == null ? null : r.getStatus().name(),
                        r.getRequestedAt(), r.getPaidAt(), r.getConfirmedAt(), r.getProcessedAt(),
                        r.getHoldExpiresAt(), r.getNote(), r.getRejectedReason()))
                .toList());
    }

    @Operation(summary = "Approve a registration request")
    @PatchMapping("/{partnerId}/registration-requests/{requestId}/approve")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<?> approveRegistration(
            @PathVariable Integer partnerId,
            @PathVariable Integer requestId,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        registrationService.approve(requestId, partnerId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Reject a registration request")
    @PatchMapping("/{partnerId}/registration-requests/{requestId}/reject")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<?> rejectRegistration(
            @PathVariable Integer partnerId,
            @PathVariable Integer requestId,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        registrationService.reject(requestId, partnerId, reason);
        return ResponseEntity.ok().build();
    }

    // ──────────────────── Partner: Key Configs (Admission Pricing) ────────────────────

    @Operation(summary = "Get active key configs for partner")
    @GetMapping("/{partnerId}/key-configs")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<List<com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.KeyConfigSummary>> getPartnerKeyConfigs(
            @PathVariable Integer partnerId, @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        return ResponseEntity.ok(keyConfigService.listByPartnerId(partnerId));
    }

    @Operation(summary = "Create or update key config for partner")
    @PostMapping("/{partnerId}/key-configs")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.KeyConfigSummary> savePartnerKeyConfig(
            @PathVariable Integer partnerId,
            @RequestBody com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest request,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        // Ensure the config belongs to this partner
        var updatedRequest = new com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest(
                request.id(),
                partnerId, // centerId is partnerId in this context
                partnerId,
                request.passType(),
                request.currencyCode(),
                request.defaultUsageCount(),
                request.pricePerEntry(),
                request.durationDays(),
                request.pricePerDay(),
                request.defaultSessions(),
                request.pricePerSession(),
                request.marketingFeatures(),
                request.marketingName()
        );
        return ResponseEntity.ok(keyConfigService.saveConfig(updatedRequest));
    }

    @Operation(summary = "Disable key config for partner")
    @PostMapping("/{partnerId}/key-configs/{configId}/disable")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION')")
    public ResponseEntity<java.util.Map<String, String>> disablePartnerKeyConfig(
            @PathVariable Integer partnerId,
            @PathVariable Integer configId,
            @AuthenticationPrincipal User user) {
        requireInScope(user, partnerId);
        var config = centerKeyConfigRepository.findById(configId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Key config not found."));
        if (!partnerId.equals(config.getPartnerId()) && !partnerId.equals(config.getCenterId())) {
            throw new ForbiddenException("Key config does not belong to this tenant.");
        }
        keyConfigService.disableConfig(configId);
        return ResponseEntity.ok(java.util.Map.of("success", "true"));
    }

    private void requireInScope(User user, Integer targetPartnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, targetPartnerId)) {
            throw new ForbiddenException("Partner is outside your tenant scope.");
        }
    }

    private void requireRootOwner(User user, Integer rootPartnerId) {
        var context = callerContextService.resolve(user);
        if (!context.isRootOwner() || !context.partnerId().equals(rootPartnerId)) {
            throw new ForbiddenException("Only the root tenant owner may manage branches.");
        }
    }

    // ──────────────────── System Admin Endpoints ────────────────────

    @Operation(summary = "System Admin: List all centers")
    @GetMapping("/admin/centers")
    public ResponseEntity<List<CenterSystemSummary>> getSystemCenters() {
        return ResponseEntity.ok(partnerService.getSystemCenters());
    }

    @Operation(summary = "System Admin: Get center detail with sub-partners")
    @GetMapping("/admin/centers/{id}")
    public ResponseEntity<CenterSystemDetail> getSystemCenterDetail(@PathVariable Integer id) {
        return ResponseEntity.ok(partnerService.getSystemCenterDetail(id));
    }

    @Operation(summary = "System Admin: Create a center with Hyper License plan")
    @PostMapping("/admin/centers")
    public ResponseEntity<RegistrationResult> createCenter(@RequestBody RegisterRequest request) {
        return ResponseEntity.ok(partnerService.createCenter(request));
    }

    @Operation(summary = "System Admin: Update center status")
    @PatchMapping("/admin/centers/{id}/status")
    public ResponseEntity<StatusUpdated> updateSystemCenterStatus(
            @PathVariable Integer id,
            @RequestParam String status) {
        return ResponseEntity.ok(partnerService.updateCenterSystemStatus(id, status));
    }

    // ──────────────────── System Admin: Partners ────────────────────

    @Operation(summary = "System Admin: List all partners (type=PARTNER) system-wide")
    @GetMapping("/admin/partners")
    public ResponseEntity<List<PartnerSystemSummary>> getSystemPartners() {
        return ResponseEntity.ok(partnerService.getSystemPartners());
    }

    @Operation(summary = "System Admin: Get partner detail by ID")
    @GetMapping("/admin/partners/{id}")
    public ResponseEntity<PartnerSystemDetail> getSystemPartnerDetail(@PathVariable Integer id) {
        return ResponseEntity.ok(partnerService.getSystemPartnerDetail(id));
    }

    @Operation(summary = "System Admin: Get partners overview stats (KPI cards)")
    @GetMapping("/admin/partners/overview")
    public ResponseEntity<PartnerSystemOverview> getSystemPartnerOverview() {
        return ResponseEntity.ok(partnerService.getSystemPartnerOverview());
    }

    @Operation(summary = "System Admin: Update partner status")
    @PatchMapping("/admin/partners/{id}/status")
    public ResponseEntity<StatusUpdated> updateSystemPartnerStatus(
            @PathVariable Integer id,
            @RequestParam String status) {
        return ResponseEntity.ok(partnerService.updateStatus(id, status));
    }

    /**
     * Danh sách chi nhánh của trung tâm CỦA CALLER. Không nhận {@code centerId} từ client
     * (ROLE-AUDIT H11-R1, P0-2: trước đây bất kỳ ai cũng liệt kê được chi nhánh của tenant khác).
     * Caller ở chi nhánh (zone owner/staff) → 403: chi nhánh không có chi nhánh con.
     */
    @Operation(summary = "Center Admin: Get child partners of the caller's own center with full stats")
    @GetMapping("/center/sub-partners")
    public ResponseEntity<List<ChildPartnerSummary>> getChildPartnersWithStats(@AuthenticationPrincipal User user) {
        var ctx = callerContextService.resolve(user);
        if (!ctx.isRootNode()) {
            throw new ForbiddenException("Only root centers have a branch list.");
        }
        return ResponseEntity.ok(partnerService.getChildPartnersWithStats(ctx.rootId()));
    }

    // ──────────────────── System Admin: Complexes (Hyper Licensing) ────────────────────

    @Operation(summary = "System Admin: List all complexes (type=COMPLEX) system-wide")
    @GetMapping("/admin/complexes")
    public ResponseEntity<List<ComplexSystemSummary>> getSystemComplexes() {
        return ResponseEntity.ok(partnerService.getSystemComplexes());
    }

    @Operation(summary = "System Admin: Get complexes overview stats (KPI cards)")
    @GetMapping("/admin/complexes/overview")
    public ResponseEntity<ComplexSystemOverview> getSystemComplexOverview() {
        return ResponseEntity.ok(partnerService.getSystemComplexOverview());
    }

    @Operation(summary = "System Admin: Create a new complex")
    @PostMapping("/admin/complexes")
    public ResponseEntity<RegistrationResult> createComplex(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(partnerService.createComplex(request));
    }

    @Operation(summary = "System Admin: Update complex status")
    @PatchMapping("/admin/complexes/{id}/status")
    public ResponseEntity<StatusUpdated> updateSystemComplexStatus(
            @PathVariable Integer id,
            @RequestParam String status) {
        return ResponseEntity.ok(partnerService.updateStatus(id, status));
    }
}
