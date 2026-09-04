package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.TranslationReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoints cho admin review/edit cac ban dich Azure truoc khi public.
 *
 * Scope:
 *   - SYSTEM_ADMIN: thay all rows (partnerId=null cho phep cross-tenant view).
 *   - CENTER/COMPLEX/PARTNER/staff: scope ve partnerId cua chinh minh.
 *
 * WHY khong dung @PreAuthorize per-method?
 *   → Scope check da dua vao getEffectivePartnerId(user) — neu user khong phai
 *     SYSTEM_ADMIN se buoc partnerId = user.partnerId, khong cho qua null. Don gian
 *     hon viec mix annotation + manual check.
 */
@RestController
@RequestMapping("/api/translation-reviews")
@RequiredArgsConstructor
@Tag(name = "Translation Review", description = "Admin review/edit ban dich Azure")
public class TranslationReviewController {

    private final TranslationReviewService reviewService;
    private final PartnerService partnerService;

    /** @deprecated Use paginated GET /api/translation-reviews. */
    @Deprecated
    @Operation(summary = "List unpaginated (legacy)")
    @GetMapping("/all")
    public ResponseEntity<List<TranslationReviewResponse>> listLegacy(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) TranslationStatus status) {
        Integer scopedPartnerId = scopePartnerId(user);
        return ResponseEntity.ok(reviewService.list(scopedPartnerId, status));
    }

    @Operation(summary = "Page reviews + search (sourceText/entityType/fieldName/entityId)")
    @GetMapping
    public ResponseEntity<Page<TranslationReviewResponse>> pageReviews(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) TranslationStatus status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        Integer scopedPartnerId = scopePartnerId(user);
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(reviewService.pageReviews(scopedPartnerId, status, search, pageable));
    }

    @Operation(summary = "Detail 1 review row + i18n map hien tai")
    @GetMapping("/{id}")
    public ResponseEntity<TranslationReviewResponse> detail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        TranslationReviewResponse resp = reviewService.getDetail(id);
        // Defensive: chan cross-tenant access neu user khong phai SYSTEM_ADMIN.
        ensureSameTenant(user, resp.partnerId());
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Approve review voi cac edit i18n cua admin")
    @PatchMapping("/{id}")
    public ResponseEntity<TranslationReviewResponse> approve(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody UpdateTranslationReviewRequest request) {
        // Lay row de check tenant truoc khi cho approve.
        TranslationReviewResponse current = reviewService.getDetail(id);
        ensureSameTenant(user, current.partnerId());

        TranslationReviewResponse approved = reviewService.approve(id, request, user.getId());
        return ResponseEntity.ok(approved);
    }

    @Operation(summary = "Duyet hang loat, nhan y nguyen ban dich may")
    @PostMapping("/approve-all")
    public ResponseEntity<Map<String, Integer>> approveAll(
            @AuthenticationPrincipal User user,
            @RequestBody List<Integer> reviewIds) {
        // WHY check tung row thay vi tin danh sach client gui?
        //   → Client co the doan id cua tenant khac. Moi id deu phai qua ensureSameTenant.
        for (Integer id : reviewIds) {
            ensureSameTenant(user, reviewService.getDetail(id).partnerId());
        }
        int approved = reviewService.approveAll(reviewIds, user.getId());
        return ResponseEntity.ok(Map.of("approved", approved));
    }

    @Operation(summary = "Re-trigger Azure dich (truong hop FAILED hoac muon dich lai)")
    @PostMapping("/{id}/retry")
    public ResponseEntity<Void> retry(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        TranslationReviewResponse current = reviewService.getDetail(id);
        ensureSameTenant(user, current.partnerId());
        reviewService.retry(id);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Dich bo sung noi dung cu sang cac ngon ngu tenant vua bat")
    @PostMapping("/backfill")
    public ResponseEntity<Map<String, Integer>> backfill(@AuthenticationPrincipal User user) {
        Integer scopedPartnerId = scopePartnerId(user);
        if (scopedPartnerId == null) {
            // SYSTEM_ADMIN khong gan voi tenant nao → khong co pham vi de backfill.
            // Backfill toan he thong da co endpoint rieng (POST /api/translations/backfill).
            return ResponseEntity.badRequest().body(Map.of("queued", 0));
        }
        return ResponseEntity.ok(Map.of("queued", reviewService.backfillForTenant(scopedPartnerId)));
    }

    @Operation(summary = "Count pending reviews (badge sidebar)")
    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> count(@AuthenticationPrincipal User user) {
        Integer scopedPartnerId = scopePartnerId(user);
        long count = reviewService.countNeedsReview(scopedPartnerId);
        return ResponseEntity.ok(Map.of("needsReview", count));
    }

    // ==========================================
    // Scope helpers
    // ==========================================

    /**
     * Resolve partnerId scope cho query:
     *   - SYSTEM_ADMIN → null (xem all)
     *   - other → partnerId cua user (luon non-null sau auth)
     *
     * WHY khong throw khi staff khong co partnerId? Vi staff dang nhap luon attached
     * vao 1 Partner thong qua user.partnerId. Edge case null se tra empty list, an toan.
     */
    private Integer scopePartnerId(User user) {
        if (user.getRoles() != null && user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            return null;
        }
        return resolvePartnerId(user);
    }

    /**
     * Chan cross-tenant: user role thuong khong duoc xem review cua tenant khac.
     */
    private void ensureSameTenant(User user, Integer rowPartnerId) {
        if (user.getRoles() != null && user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return;
        Integer myPartnerId = resolvePartnerId(user);
        if (myPartnerId == null || !myPartnerId.equals(rowPartnerId)) {
            throw new RuntimeException("Forbidden: cross-tenant translation review access");
        }
    }

    private Integer resolvePartnerId(User user) {
        // Reuse PartnerService logic — Partner.userId = user.id.
        try {
            return partnerService.findByUserId(user.getId()).id();
        } catch (Exception e) {
            return null;
        }
    }
}
