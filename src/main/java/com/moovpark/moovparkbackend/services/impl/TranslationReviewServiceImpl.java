package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.TranslationReviewVersion;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.repositories.TranslationReviewVersionRepository;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import com.moovpark.moovparkbackend.services.TranslationReviewService;
import com.moovpark.moovparkbackend.services.TenantTranslationCatalog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Implementation cho workflow review ban dich Azure.
 *
 * WHY tach service rieng?
 *   → Translation domain dang gan vao TranslationListener (write side). Review la
 *     read+approve workflow rieng → tach giup test/scope ro rang.
 *
 * WHY goi truc tiep TranslationListener thay vi inject util?
 *   → Listener da co switch route entity → Map<lang, text>. Re-implement o service
 *     se duplicate logic. Listener expose 2 method public (readCurrentI18n, writeI18n)
 *     vua phai → khong leak chi tiet di sau.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TranslationReviewServiceImpl implements TranslationReviewService {

    private final TranslationReviewRepository reviewRepository;
    private final TranslationReviewVersionRepository versionRepository;
    private final TranslationListener translationListener;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantTranslationCatalog tenantTranslationCatalog;
    private final NotificationService notificationService;
    private final PartnerRepository partnerRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TranslationReviewResponse> list(Integer partnerId, TranslationStatus status) {
        // Filter combo: cho phep null partnerId (SYSTEM_ADMIN view all).
        List<TranslationReview> rows;
        if (partnerId != null && status != null) {
            rows = reviewRepository.findByPartnerIdAndStatusOrderByCreatedAtDesc(partnerId, status);
        } else if (partnerId != null) {
            rows = reviewRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);
        } else if (status != null) {
            rows = reviewRepository.findByStatusOrderByCreatedAtDesc(status);
        } else {
            rows = reviewRepository.findAll();
        }
        return rows.stream().map(r -> toResponse(r, null)).toList();
    }

    /**
     * Paginated review list — single JPQL với conditional filter.
     *
     * WHY KHONG load i18n trong list view?
     *   → i18n map co the to (10 lang × 200-2000 chars) — payload bloat. Detail view
     *     moi load i18n. Trade-off: list nhanh, click vao row → fetch detail.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<TranslationReviewResponse> pageReviews(
            Integer partnerId, TranslationStatus status, String search, Pageable pageable) {
        String normalizedSearch = (search == null) ? "" : search.trim();
        return reviewRepository.pageReviews(partnerId, status, normalizedSearch, pageable)
                .map(r -> toResponse(r, null));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> partnerIdsOf(List<Integer> reviewIds) {
        Map<Integer, Integer> partnerById = new java.util.HashMap<>();
        reviewRepository.findAllById(reviewIds.stream().filter(java.util.Objects::nonNull).distinct().toList())
                .forEach(row -> partnerById.put(row.getId(), row.getPartnerId()));
        List<Integer> result = new java.util.ArrayList<>(reviewIds.size());
        for (Integer id : reviewIds) {
            if (!partnerById.containsKey(id)) {
                throw new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("TranslationReview not found: " + id);
            }
            result.add(partnerById.get(id));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public TranslationReviewResponse getDetail(Integer reviewId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("TranslationReview not found: " + reviewId));
        // Load i18n map hien tai tu entity → admin sua tu day.
        Map<String, String> i18n = translationListener.readCurrentI18n(
                row.getEntityType(), row.getEntityId(), row.getFieldName());
        return toResponse(row, i18n);
    }

    @Override
    @Transactional
    public TranslationReviewResponse reject(Integer reviewId, String reason, Integer reviewerUserId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException(
                        "TranslationReview not found: " + reviewId));
        String trimmed = reason == null ? "" : reason.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("A rejection reason is required.");
        }
        row.setStatus(TranslationStatus.REJECTED);
        row.setRejectionReason(trimmed.length() > 2000 ? trimmed.substring(0, 2000) : trimmed);
        row.setReviewedAt(LocalDateTime.now());
        row.setReviewedBy(reviewerUserId);
        TranslationReview saved = reviewRepository.save(row);
        saveVersion(saved, saved.getDraftI18n(), trimmed, reviewerUserId);
        log.info("TranslationReview #{} REJECTED by user#{}: {}", reviewId, reviewerUserId, trimmed);
        notifyRejected(saved, saved.getRejectionReason());
        return toResponse(saved, saved.getDraftI18n());
    }

    /**
     * TC-F-10: tell the submitter AND the tenant owner. WHY both: the submitter has to fix the text, the owner is
     * accountable for what the center publishes. Rows from before submitted_by_user_id existed notify the owner only.
     *
     * <p>WHY swallow failures: a notification must never undo a rejection the reviewer already made (the
     * notification service also swallows its own delivery errors; this guards the owner lookup).</p>
     */
    private void notifyRejected(TranslationReview row, String reason) {
        try {
            Partner partner = row.getPartnerId() == null ? null : partnerRepository.findById(row.getPartnerId()).orElse(null);
            if (partner == null) return;
            Integer rootId = partner.resolveTenantRootId();
            Partner root = rootId == null ? null
                    : rootId.equals(partner.getId()) ? partner : partnerRepository.findById(rootId).orElse(null);
            Integer ownerUserId = root == null ? null : root.getUserId();
            String subject = row.getEntityType() + "#" + row.getEntityId() + "." + row.getFieldName() + " — " + reason;

            java.util.Set<Integer> recipients = new java.util.LinkedHashSet<>();
            if (row.getSubmittedByUserId() != null) recipients.add(row.getSubmittedByUserId());
            if (ownerUserId != null) recipients.add(ownerUserId); // Set: owner who also submitted is told once
            for (Integer userId : recipients) {
                notificationService.notifyStaffUser(rootId, userId, StaffNotice.TRANSLATION_REJECTED, subject,
                        "/admin/translation-reviews");
            }
        } catch (Exception ex) {
            log.warn("Could not notify rejection of TranslationReview #{}: {}", row.getId(), ex.getMessage());
        }
    }

    @Override
    @Transactional
    public TranslationReviewResponse approve(Integer reviewId,
                                             UpdateTranslationReviewRequest request,
                                             Integer reviewerUserId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("TranslationReview not found: " + reviewId));

        // Khi tenant bat cong duyet, ban dich may nam o draftI18n chu khong o entity.
        // Cho phep FE bam "Duyet" ma khong gui body → lay thang ban nhap lam ban duyet.
        Map<String, String> approved = (request != null && request.i18n() != null && !request.i18n().isEmpty())
                ? request.i18n()
                : row.getDraftI18n();

        if (approved == null || approved.isEmpty()) {
            throw new IllegalArgumentException("Khong co noi dung de duyet: body rong va cung khong co ban nhap");
        }
        assertPlaceholders(row.getSourceText(), approved);

        // Ghi de i18n cua entity bang map admin gui len (hoac ban nhap).
        // WHY khong fire event lai? Khong de tranh loop dich (admin da edit, khong can Azure).
        translationListener.writeI18n(row.getEntityType(), row.getEntityId(),
                row.getFieldName(), approved, row.getPartnerId());

        row.setStatus(TranslationStatus.APPROVED);
        row.setReviewedAt(LocalDateTime.now());
        row.setReviewedBy(reviewerUserId);
        // Ban nhap da duoc xuat ban → khong con gi cho duyet. Giu lai chi lam FE hien nham
        // "dang cho duyet" cho mot hang da duyet xong.
        row.setDraftI18n(null);
        TranslationReview saved = reviewRepository.save(row);
        saveVersion(saved, approved, null, reviewerUserId);

        log.info("TranslationReview #{} APPROVED by user#{} ({}#{} field={})",
                reviewId, reviewerUserId, row.getEntityType(), row.getEntityId(), row.getFieldName());
        return toResponse(saved, approved);
    }

    /**
     * Duyet hang loat — nhan y nguyen ban dich may, khong sua.
     *
     * <p>WHY can cai nay? Moi FIELD la mot hang review. Mot tenant sua trang landing co the
     * sinh vai chuc hang cung luc. Bat cong duyet ma bat admin bam tung hang thi ho se tat
     * cong duyet ngay hom sau. Duyet hang loat giu cho tinh nang nay dung duoc that.</p>
     *
     * @return so hang thuc su duoc duyet (bo qua hang khong co gi de duyet).
     */
    @Override
    @Transactional
    public int approveAll(List<Integer> reviewIds, Integer reviewerUserId) {
        if (reviewIds == null || reviewIds.isEmpty()) return 0;

        // Nạp trước cả lô 1 câu → findById trong vòng lặp trúng cache cấp 1.
        reviewRepository.findAllById(reviewIds.stream().filter(java.util.Objects::nonNull).distinct().toList());
        int approved = 0;
        for (Integer id : reviewIds) {
            TranslationReview row = reviewRepository.findById(id).orElse(null);
            if (row == null) continue;

            Map<String, String> draft = row.getDraftI18n();
            if (draft == null || draft.isEmpty()) {
                // Tenant khong bat cong duyet (ban dich da o entity) → chi danh dau da duyet.
                if (row.getStatus() == TranslationStatus.NEEDS_REVIEW) {
                    row.setStatus(TranslationStatus.APPROVED);
                    row.setReviewedAt(LocalDateTime.now());
                    row.setReviewedBy(reviewerUserId);
                    reviewRepository.save(row);
                    approved++;
                }
                continue;
            }

            translationListener.writeI18n(row.getEntityType(), row.getEntityId(),
                    row.getFieldName(), draft, row.getPartnerId());
            row.setStatus(TranslationStatus.APPROVED);
            row.setReviewedAt(LocalDateTime.now());
            row.setReviewedBy(reviewerUserId);
            row.setDraftI18n(null);
            reviewRepository.save(row);
            approved++;
        }

        log.info("Bulk approve: {}/{} hang duoc duyet boi user#{}", approved, reviewIds.size(), reviewerUserId);
        return approved;
    }

    @Override
    @Transactional
    public void retry(Integer reviewId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("TranslationReview not found: " + reviewId));

        // Re-fire event → listener pickup → goi Azure → update i18n + upsert review row.
        // WHY re-publish thay vi goi truc tiep translationService?
        //   → Giu kien truc nhat quan: moi dich deu di qua event pipeline.
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                row.getEntityType(), row.getEntityId(), row.getFieldName(),
                row.getSourceText(), row.getSourceLang(), row.getPartnerId(),
                // a reviewer's retry must not turn the reviewer into the "submitter"
                row.getSubmittedByUserId()));

        // Tam set status PENDING — listener se update lai NEEDS_REVIEW khi xong.
        row.setStatus(TranslationStatus.PENDING);
        reviewRepository.save(row);
        log.info("TranslationReview #{} RETRY queued", reviewId);
    }

    /**
     * Dich bo sung cho tenant: ban lai event cho MOI field dang ton tai trong source catalog.
     *
     * <p>WHY duyet tren bang translation_reviews thay vi quet tung repository?
     *   → Moi field tung di qua pipeline deu de lai dung mot hang o day, kem san
     *     entityType/entityId/fieldName/sourceText/sourceLang. Duyet o day phu HET moi
     *     loai noi dung (faq, blog, landing copy, legal page, academy...) ma khong phai
     *     liet ke ~20 repository — danh sach ma chac chan se lac hau khi them entity moi.</p>
     *
     * <p>Khong ton tien dich lai: listener so sanh source text voi snapshot; source khong
     * doi thi chi goi Azure cho ngon ngu CON THIEU. Tenant vua bat them tieng Phap se chi
     * tra phi cho tieng Phap.</p>
     *
     * @return so field da duoc xep hang dich.
     */
    @Override
    @Transactional
    public int backfillForTenant(Integer partnerId) {
        if (partnerId == null) return 0;

        List<TranslatableContentSavedEvent> fields = tenantTranslationCatalog.scan(partnerId);
        fields.forEach(eventPublisher::publishEvent);
        log.info("Backfill dich bo sung cho partner#{}: xep hang {} field tu source catalog",
                partnerId, fields.size());
        return fields.size();
    }

    @Override
    @Transactional(readOnly = true)
    public long countNeedsReview(Integer partnerId) {
        if (partnerId == null) {
            return reviewRepository.countByStatus(TranslationStatus.NEEDS_REVIEW);
        }
        return reviewRepository.countByPartnerIdAndStatus(partnerId, TranslationStatus.NEEDS_REVIEW);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TranslationReviewResponse.Version> history(Integer reviewId) {
        return versionRepository.findByReviewIdOrderByCreatedAtDesc(reviewId).stream()
                .map(v -> new TranslationReviewResponse.Version(v.getId(), v.getStatus(), v.getI18n(),
                        v.getRejectionReason(), v.getReviewedBy(), v.getCreatedAt()))
                .toList();
    }

    /**
     * Placeholders such as {name} or {count} are code, not prose. A translation that
     * changes them crashes the public page, so reject the mismatch before publishing.
     */
    private static void assertPlaceholders(String source, Map<String, String> translations) {
        var expected = placeholders(source);
        if (expected.isEmpty()) return;
        for (var entry : translations.entrySet()) {
            if (!placeholders(entry.getValue()).equals(expected)) {
                throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                        "TRANSLATION_PLACEHOLDER_MISMATCH",
                        "Translation for '" + entry.getKey() + "' must keep the placeholders " + expected + ".");
            }
        }
    }

    private static java.util.Set<String> placeholders(String text) {
        if (text == null) return java.util.Set.of();
        var matcher = java.util.regex.Pattern.compile("\\{([a-zA-Z0-9_]+)}").matcher(text);
        var out = new java.util.TreeSet<String>();
        while (matcher.find()) out.add(matcher.group(1));
        return out;
    }

    private void saveVersion(TranslationReview row, Map<String, String> i18n, String rejectionReason, Integer reviewerId) {
        TranslationReviewVersion version = new TranslationReviewVersion();
        version.setReviewId(row.getId());
        version.setStatus(row.getStatus().name());
        version.setI18n(i18n);
        version.setRejectionReason(rejectionReason);
        version.setReviewedBy(reviewerId);
        version.setCreatedAt(LocalDateTime.now());
        versionRepository.save(version);
    }

    private TranslationReviewResponse toResponse(TranslationReview r, Map<String, String> i18n) {
        return new TranslationReviewResponse(
                r.getId(),
                r.getEntityType(),
                r.getEntityId(),
                r.getFieldName(),
                r.getPartnerId(),
                r.getSourceLang(),
                r.getSourceText(),
                r.getStatus(),
                r.getCreatedAt(),
                r.getReviewedAt(),
                r.getReviewedBy(),
                r.getRejectionReason(),
                i18n,
                r.getDraftI18n()
        );
    }
}
