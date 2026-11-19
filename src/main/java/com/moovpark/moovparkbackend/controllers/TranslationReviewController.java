package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TranslationReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Endpoints cho admin review/edit cac ban dich Azure truoc khi public.
 *
 * Scope (ROLE-AUDIT H12 FO-2, P0-3):
 *   - SYSTEM_ADMIN: thay all rows (partnerId=null) — nhận diện bằng ROLE tường minh.
 *   - CENTER/COMPLEX/PARTNER: scope về node của chính mình qua {@link CallerContextService}.
 *   - Mọi principal khác (teacher/parent/staff) bị chặn ở @PreAuthorize; và nếu lọt tới
 *     đây thì {@code ctx.partnerId()} fail-closed, KHÔNG còn nhánh {@code catch → null = xem tất cả}.
 */
@RestController
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'CENTER', 'COMPLEX', 'PARTNER')")
@RequestMapping("/api/translation-reviews")
@RequiredArgsConstructor
@Tag(name = "Translation Review", description = "Admin review/edit ban dich Azure")
public class TranslationReviewController {

    private final TranslationReviewService reviewService;
    private final CallerContextService callerContextService;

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

    public record RejectRequest(String reason) {}

    @Operation(summary = "Reject a draft translation with a reason")
    @PostMapping("/{id}/reject")
    public ResponseEntity<TranslationReviewResponse> reject(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody RejectRequest request) {
        TranslationReviewResponse current = reviewService.getDetail(id);
        ensureSameTenant(user, current.partnerId());
        return ResponseEntity.ok(reviewService.reject(id, request.reason(), user.getId()));
    }

    @Operation(summary = "Decision history of one review")
    @GetMapping("/{id}/history")
    public ResponseEntity<List<TranslationReviewResponse.Version>> history(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        TranslationReviewResponse current = reviewService.getDetail(id);
        ensureSameTenant(user, current.partnerId());
        return ResponseEntity.ok(reviewService.history(id));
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
        // Partner của cả lô: 1 câu; resolve caller 1 lần (trước: getDetail + resolve cho MỖI id).
        List<Integer> partnerIds = reviewService.partnerIdsOf(reviewIds);
        Integer mine = scopePartnerId(user);
        if (mine != null) {
            for (Integer rowPartnerId : partnerIds) {
                if (!mine.equals(rowPartnerId)) {
                    throw new ForbiddenException("This translation belongs to another center.");
                }
            }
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
     * SYSTEM_ADMIN → null (xem tất cả). Persona tenant → node của mình.
     * PARENT/TEACHER không tới được đây (PreAuthorize); nếu tới, {@code partnerId()} ném 403.
     */
    private Integer scopePartnerId(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        return ctx.isSystemAdmin() ? null : ctx.partnerId();
    }

    /** Chặn cross-tenant với endpoint theo {id}. */
    private void ensureSameTenant(User user, Integer rowPartnerId) {
        Integer mine = scopePartnerId(user);
        if (mine == null) return; // SYSTEM_ADMIN
        if (!mine.equals(rowPartnerId)) {
            throw new ForbiddenException("This translation belongs to another center.");
        }
    }
}
