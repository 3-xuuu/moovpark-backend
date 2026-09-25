package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.UpdateLegalPagesRequest;
import com.moovpark.moovparkbackend.dto.request.PartnerRequests.UpdateTenantDraftRequest;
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

    /**
     * WHY 200 + status thay vì 423/410 khi tạm ngưng: đây không phải lỗi của request —
     * tenant tồn tại, chỉ là website đang không hiển thị. FE render trang "tạm ngưng"
     * có tên + logo; 404 vẫn dành cho slug không tồn tại.
     */
    @Operation(summary = "Public website availability for a slug: ACTIVE | SUSPENDED (public, no auth)")
    @GetMapping("/api/public/tenants/{slug}/availability")
    public ResponseEntity<PublicTenantAvailability> getAvailability(@PathVariable String slug) {
        return ResponseEntity.ok(tenantService.getPublicAvailability(slug));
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
    public ResponseEntity<List<PublicTeacherResponse>> getPublicTeachers(
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(tenantService.getPublicTeachers(slug, resolved));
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

    // ==========================================
    // DRAFT (B1) — sua khong dung len trang that, xem truoc roi moi xuat ban
    // ==========================================

    /**
     * Ghi đè draft (layoutConfig/landingCopy). PATCH semantics — field null trong
     * body = không đụng draft field đó. KHÔNG apply lên trang thật.
     */
    @Operation(summary = "Save draft (layoutConfig/landingCopy) — KHÔNG apply lên trang thật.")
    @PatchMapping("/api/partner/tenant-info/draft")
    public ResponseEntity<TenantAdminInfo> saveDraft(
            @AuthenticationPrincipal User user,
            @RequestBody UpdateTenantDraftRequest body) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.saveDraft(
                partnerId, body.layoutConfig(), body.landingCopy(), body.navConfig(),
                body.contentBlocks(), body.pageConfigs(), body.template()));
    }

    /**
     * Nội dung 3 trang pháp lý (/privacy /refund /terms) — bản RAW theo source lang
     * để đổ vào form admin (tab "Trang pháp lý" trong Nội dung website).
     */
    @Operation(summary = "Lấy nội dung 3 trang pháp lý (bản gốc, chưa dịch).")
    @GetMapping("/api/partner/legal-pages")
    public ResponseEntity<java.util.Map<String, com.moovpark.moovparkbackend.models.LegalDoc>> getLegalPages(
            @AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.getLegalPages(partnerId));
    }

    /** Ghi LIVE ngay — KHÔNG qua draft (màn soạn không có DraftStatusBar). */
    @Operation(summary = "Lưu nội dung 3 trang pháp lý — áp dụng ngay lên trang thật.")
    @PutMapping("/api/partner/legal-pages")
    public ResponseEntity<TenantAdminInfo> updateLegalPages(
            @AuthenticationPrincipal User user,
            @RequestBody UpdateLegalPagesRequest body) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.updateLegalPages(partnerId, body.legalPages()));
    }

    /** Copy draft → live (chỉ field đang có draft), null draft sau khi xong. */
    @Operation(summary = "Publish draft hiện tại lên trang thật.")
    @PostMapping("/api/partner/tenant-info/draft/publish")
    public ResponseEntity<TenantAdminInfo> publishDraft(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.publishDraft(partnerId));
    }

    /** Xoá draft, KHÔNG đụng trang thật. */
    @Operation(summary = "Huỷ draft hiện tại — KHÔNG đụng trang thật.")
    @DeleteMapping("/api/partner/tenant-info/draft")
    public ResponseEntity<TenantAdminInfo> discardDraft(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.discardDraft(partnerId));
    }

    /**
     * Preview landing với draft chưa xuất bản — CHỈ tenant xem draft của chính
     * mình. `slug` truyền tường minh (không suy từ JWT) để chặn đúng trường hợp
     * admin đang xem nhầm URL preview của tenant khác (xem TenantServiceImpl.
     * getPublicLandingPreview — so `partner.getId()` với requesterPartnerId, KHÔNG
     * phải chỉ dựa vào JWT hợp lệ là đủ).
     */
    @Operation(summary = "Preview landing page với draft chưa xuất bản (auth, chỉ tenant của chính mình).")
    @GetMapping("/api/partner/tenant-info/preview")
    public ResponseEntity<PublicLandingResponse> getLandingPreview(
            @AuthenticationPrincipal User user,
            @RequestParam String slug,
            @RequestParam(required = false) String lang) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        String resolved = (lang != null && !lang.isBlank()) ? lang : LocalizationHelper.DEFAULT_LANG;
        return ResponseEntity.ok(tenantService.getPublicLandingPreview(partnerId, slug, resolved));
    }

    /**
     * Đếm nội dung theo section (§9.6) — editor cảnh báo "section đang BẬT nhưng
     * chưa có nội dung". Key = SectionKey (FE), value = số bản ghi đang hiển thị
     * công khai.
     */
    @Operation(summary = "Đếm nội dung theo section — cho editor cảnh báo section bật nhưng rỗng.")
    @GetMapping("/api/partner/tenant-info/content-counts")
    public ResponseEntity<java.util.Map<String, Integer>> getContentCounts(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(tenantService.getContentCounts(partnerId));
    }

    /** Request body cho assign-slug. */
    public record AssignSlugRequest(String slug) {}

    /** Response wrapper cho suggest-slug. */
    public record SlugSuggestionResponse(String slug) {}
}
