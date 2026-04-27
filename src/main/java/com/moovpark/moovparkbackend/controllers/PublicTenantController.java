package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Public Tenant Controller — phục vụ subdomain landing pages.
 *
 * WHY 2 base path?
 * -> /api/public/tenants/{slug}: public endpoint, không cần auth (visitor xem trang).
 * -> /api/partner/tenant-info:    authenticated, Partner xem info subdomain của mình.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Public Tenant", description = "Subdomain landing pages + admin tenant info")
public class PublicTenantController {

    private final TenantService tenantService;
    private final PartnerService partnerService;

    // ==========================================
    // PUBLIC: Visitor truy cập subdomain
    // ==========================================

    @Operation(summary = "Resolve subdomain slug -> tenant info (public, no auth). " +
            "Translatable fields (introduction, slogan) are localized theo Accept-Language hoac ?lang=.")
    @GetMapping("/api/public/tenants/{slug}")
    public ResponseEntity<PublicTenantResponse> getTenantBySlug(
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(tenantService.getTenantBySlug(slug, resolved));
    }

    @Operation(summary = "Get programs + courses for tenant landing page (public, no auth). Localized.")
    @GetMapping("/api/public/tenants/{slug}/courses")
    public ResponseEntity<List<PublicProgramResponse>> getPublicCourses(
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(tenantService.getPublicCourses(slug, resolved));
    }

    @Operation(summary = "Get active teachers for tenant landing page (public, no auth)")
    @GetMapping("/api/public/tenants/{slug}/teachers")
    public ResponseEntity<List<PublicTeacherResponse>> getPublicTeachers(@PathVariable String slug) {
        return ResponseEntity.ok(tenantService.getPublicTeachers(slug));
    }

    /**
     * Aggregated endpoint — gop tenant + programs + teachers cho landing page.
     * WHY: FE [slug]/page.tsx chi can 1 RTT thay vi 3 (giam ~300-600ms cross-region).
     * BE chay 3 query trong cung 1 read-only transaction → tan dung connection + Hibernate cache.
     */
    @Operation(summary = "Aggregated landing payload (tenant + programs + teachers) — single RTT. " +
            "Translatable fields localized theo Accept-Language hoac ?lang=.")
    @GetMapping("/api/public/tenants/{slug}/landing")
    public ResponseEntity<PublicLandingResponse> getPublicLanding(
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(tenantService.getPublicLanding(slug, resolved));
    }

    // ==========================================
    // ADMIN: Partner xem/quản lý subdomain của mình
    // ==========================================

    @Operation(summary = "Get current partner's tenant/subdomain info")
    @GetMapping("/api/partner/tenant-info")
    public ResponseEntity<TenantAdminInfo> getAdminInfo(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.getAdminInfo(partnerId));
    }

    /**
     * WHY endpoint riêng để ensure slug?
     * -> User muốn kích hoạt subdomain ngay khi upgrade xong, không chờ IPN.
     *    Hoặc legacy Partner (tạo trước khi có field slug) tự trigger.
     */
    @Operation(summary = "Ensure partner has a slug (auto-generate if missing)")
    @PostMapping("/api/partner/tenant-info/ensure-slug")
    public ResponseEntity<TenantAdminInfo> ensureSlug(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        tenantService.ensureSlug(partnerId);
        return ResponseEntity.ok(tenantService.getAdminInfo(partnerId));
    }
}
