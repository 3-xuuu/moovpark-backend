package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.TranslationReview;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.TranslationReviewRepository;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TranslationReviewService;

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
    private final TranslationListener translationListener;
    private final ApplicationEventPublisher eventPublisher;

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
    public TranslationReviewResponse getDetail(Integer reviewId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("TranslationReview not found: " + reviewId));
        // Load i18n map hien tai tu entity → admin sua tu day.
        Map<String, String> i18n = translationListener.readCurrentI18n(
                row.getEntityType(), row.getEntityId(), row.getFieldName());
        return toResponse(row, i18n);
    }

    @Override
    @Transactional
    public TranslationReviewResponse approve(Integer reviewId,
                                             UpdateTranslationReviewRequest request,
                                             Integer reviewerUserId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("TranslationReview not found: " + reviewId));

        if (request.i18n() == null || request.i18n().isEmpty()) {
            throw new IllegalArgumentException("i18n map cannot be empty when approving");
        }

        // Ghi de i18n cua entity bang map admin gui len.
        // WHY khong fire event lai? Khong de tranh loop dich (admin da edit, khong can Azure).
        translationListener.writeI18n(row.getEntityType(), row.getEntityId(),
                row.getFieldName(), request.i18n());

        row.setStatus(TranslationStatus.APPROVED);
        row.setReviewedAt(LocalDateTime.now());
        row.setReviewedBy(reviewerUserId);
        TranslationReview saved = reviewRepository.save(row);

        log.info("TranslationReview #{} APPROVED by user#{} ({}#{} field={})",
                reviewId, reviewerUserId, row.getEntityType(), row.getEntityId(), row.getFieldName());
        return toResponse(saved, request.i18n());
    }

    @Override
    @Transactional
    public void retry(Integer reviewId) {
        TranslationReview row = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("TranslationReview not found: " + reviewId));

        // Re-fire event → listener pickup → goi Azure → update i18n + upsert review row.
        // WHY re-publish thay vi goi truc tiep translationService?
        //   → Giu kien truc nhat quan: moi dich deu di qua event pipeline.
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                row.getEntityType(), row.getEntityId(), row.getFieldName(),
                row.getSourceText(), row.getSourceLang(), row.getPartnerId()));

        // Tam set status PENDING — listener se update lai NEEDS_REVIEW khi xong.
        row.setStatus(TranslationStatus.PENDING);
        reviewRepository.save(row);
        log.info("TranslationReview #{} RETRY queued", reviewId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countNeedsReview(Integer partnerId) {
        if (partnerId == null) {
            return reviewRepository.countByStatus(TranslationStatus.NEEDS_REVIEW);
        }
        return reviewRepository.countByPartnerIdAndStatus(partnerId, TranslationStatus.NEEDS_REVIEW);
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
                i18n
        );
    }
}
