package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TenantMapRequests.*;
import com.moovpark.moovparkbackend.dto.response.TenantMapResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.TenantMapService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Tenant Map Controller — admin endpoints (Partner authenticated).
 *
 * WHY chi co admin endpoint, khong co public endpoint?
 *   -> Map brief duoc embed vao PublicTenantResponse roi (1 RTT cho landing).
 *      Tao thêm GET /api/public/tenants/{slug}/map se la duplicate. Chi can
 *      khi nao map qua nang -> tach lazy-load thi mo endpoint sau.
 *
 * Auth pattern: dung @AuthenticationPrincipal lay User -> partnerService
 * resolve partnerId. Same pattern voi PublicTenantController.
 */
@RestController
@RequestMapping("/api/partner/tenant-map")
@RequiredArgsConstructor
@Tag(name = "Tenant Map", description = "Partner cau hinh map 2D (image + pins) cho COMPLEX")
public class TenantMapController {

    private final TenantMapService tenantMapService;
    private final PartnerService partnerService;

    @Operation(summary = "Get current partner's tenant map config (auto-create if missing)")
    @GetMapping
    public ResponseEntity<TenantMapResponse> getMyMap(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantMapService.getAdminMap(partnerId));
    }

    /**
     * WHY POST + multipart thay vi PUT?
     *   -> Spring Security + multipart hoat dong tot voi POST. PUT multipart
     *      su dung duoc nhung 1 so reverse proxy buffer khac voi POST -> rui
     *      ro behaviors khac nhau. Theo cach UploadController da dung POST
     *      cho consistency.
     */
    @Operation(summary = "Upload (or replace) the map image. Sets mode=IMAGE_2D on success.")
    @PostMapping(value = "/image", consumes = "multipart/form-data")
    public ResponseEntity<TenantMapResponse> uploadImage(
            @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantMapService.uploadImage(partnerId, file));
    }

    @Operation(summary = "Update map render mode (IMAGE_2D | SCENE_3D_AUTO | NONE)")
    @PutMapping("/mode")
    public ResponseEntity<TenantMapResponse> updateMode(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody UpdateMapModeRequest body) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantMapService.updateMode(partnerId, body));
    }

    @Operation(summary = "Replace ALL pins on the map (PUT semantics).")
    @PutMapping("/pins")
    public ResponseEntity<TenantMapResponse> replacePins(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ReplaceMapPinsRequest body) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantMapService.replacePins(partnerId, body));
    }

    @Operation(summary = "Delete the map config (image + pins). FE falls back to auto 3D scene.")
    @DeleteMapping
    public ResponseEntity<Void> deleteMap(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        tenantMapService.deleteMap(partnerId);
        return ResponseEntity.noContent().build();
    }
}
