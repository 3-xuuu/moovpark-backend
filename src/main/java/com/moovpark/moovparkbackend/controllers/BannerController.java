package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.BannerResponses.BannerResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.BannerService;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ChatMembershipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * BannerController — Partner banner management.
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 *
 * <p>WHY {@code GET /banners} được tag [BOTH]: Mobile Parent dùng endpoint này
 * để hiển thị banner trên home screen (thay cho .NET {@code getBannersByPartner}).
 * Web portal cũng dùng để quản lý danh sách banner.</p>
 */
@RestController
@RequestMapping("/api/partners/{partnerId}/banners")
@RequiredArgsConstructor
@Tag(name = "Banners", description = "Partner Banner Management — [BOTH] for list/get, [WEB] for CRUD")
public class BannerController {

    private final BannerService bannerService;
    private final CallerContextService callerContextService;
    private final ChatMembershipService chatMembershipService;
    private final PartnerRepository partnerRepository;

    /**
     * [BOTH] Danh sách banner của partner — mobile dùng cho home screen, web dùng cho quản lý.
     */
    @Operation(summary = "[BOTH] Get all banners for a partner")
    @GetMapping
    public ResponseEntity<List<BannerResponse>> getBanners(
            @PathVariable Integer partnerId, @AuthenticationPrincipal User user) {
        assertReadable(user, partnerId);
        return ResponseEntity.ok(bannerService.getBanners(partnerId));
    }

    @Operation(summary = "[BOTH] Get banner details")
    @GetMapping("/{id}")
    public ResponseEntity<BannerResponse> getBanner(
            @PathVariable Integer partnerId, @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        assertReadable(user, partnerId);
        return ResponseEntity.ok(bannerService.getBanner(id, partnerId));
    }

    // [D] GET [BOTH] mở cho parent app đọc banner. CRUD chỉ staff (web).
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "[WEB] Upload a new banner image")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BannerResponse> saveBanner(
            @PathVariable Integer partnerId,
            @RequestPart("image") MultipartFile imageFile,
            @RequestParam(required = false) String link,
            @AuthenticationPrincipal User user) {
        assertWritable(user, partnerId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bannerService.saveBanner(partnerId, imageFile, link));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "[WEB] Toggle banner active status (max 3 active)")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<BannerResponse> toggleActive(
            @PathVariable Integer partnerId, @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        assertWritable(user, partnerId);
        return ResponseEntity.ok(bannerService.toggleActive(id, partnerId));
    }

    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER')")
    @Operation(summary = "[WEB] Delete a banner and its image file")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBanner(@PathVariable Integer partnerId, @PathVariable Integer id,
                             @AuthenticationPrincipal User user) {
        assertWritable(user, partnerId);
        bannerService.deleteBanner(id, partnerId);
    }

    private void assertWritable(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Banner partner is outside your tenant scope.");
        }
    }

    private void assertReadable(User user, Integer partnerId) {
        Integer userRoot = chatMembershipService.rootIdForUser(user.getId());
        Integer requestedRoot = partnerRepository.findById(partnerId)
                .map(p -> p.resolveTenantRootId())
                .orElse(null);
        if (userRoot == null || !userRoot.equals(requestedRoot)) {
            throw new ForbiddenException("Banner partner is outside your tenant scope.");
        }
    }
}
