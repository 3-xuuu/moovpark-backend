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
     * -> Legacy: User upgrade xong gọi trực tiếp để auto-generate slug từ name.
     *    Đã deprecated từ khi có {@code POST /assign-slug} — user pick slug.
     *    Giữ lại cho fallback an toàn (vd admin tools).
     */
    @Deprecated
    @Operation(summary = "[DEPRECATED] Auto-generate slug from name. Use POST /assign-slug instead.")
    @PostMapping("/api/partner/tenant-info/ensure-slug")
    public ResponseEntity<TenantAdminInfo> ensureSlug(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        tenantService.ensureSlug(partnerId);
        return ResponseEntity.ok(tenantService.getAdminInfo(partnerId));
    }

    /**
     * User-driven slug assignment. LOCK vinh vien sau khi assign thanh cong.
     *
     * WHY POST + body thay vi PUT?
     *   -> Dung "assign" la create-once semantic: lan dau gan = create resource
     *      (slug). PUT goi y idempotent + replace, nhung day la create-once
     *      voi lock -> POST chinh xac hon.
     */
    @Operation(summary = "Assign user-chosen slug to partner. Slug becomes locked once assigned.")
    @PostMapping("/api/partner/tenant-info/assign-slug")
    public ResponseEntity<TenantAdminInfo> assignSlug(
            @AuthenticationPrincipal User user,
            @RequestBody AssignSlugRequest body) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        tenantService.assignSlug(partnerId, body.slug());
        return ResponseEntity.ok(tenantService.getAdminInfo(partnerId));
    }

    /**
     * Live availability check — UI debounce 300ms goi khi user go.
     * KHONG mutate database.
     */
    @Operation(summary = "Check if a slug is available (format + uniqueness). Read-only.")
    @GetMapping("/api/partner/tenant-info/check-slug")
    public ResponseEntity<SlugCheckResponse> checkSlug(
            @AuthenticationPrincipal User user,
            @RequestParam("slug") String slug) {
        // Auth required de chong abuse (brute-force probe taken slugs).
        // partnerService.findByUserId throw 401 neu khong co user.
        partnerService.findByUserId(user.getId());
        return ResponseEntity.ok(tenantService.checkSlugAvailability(slug));
    }

    /**
     * Goi y slug khoi tao tu ten partner — UI prefill input khi mo modal.
     */
    @Operation(summary = "Suggest an initial slug derived from partner name.")
    @GetMapping("/api/partner/tenant-info/suggest-slug")
    public ResponseEntity<SlugSuggestionResponse> suggestSlug(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(new SlugSuggestionResponse(tenantService.suggestSlug(partnerId)));
    }

    /** Request body cho assign-slug. */
    public record AssignSlugRequest(String slug) {}

    /** Response wrapper cho suggest-slug. */
    public record SlugSuggestionResponse(String slug) {}
}
