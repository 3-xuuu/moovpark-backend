package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;

import java.util.List;

public interface TranslationReviewService {

    /**
     * List review rows.
     *
     * @param partnerId  null → SYSTEM_ADMIN view all; non-null → tenant scope.
     * @param status     null → all statuses; non-null → filter cu the (NEEDS_REVIEW thuong dung).
     */
    List<TranslationReviewResponse> list(Integer partnerId, TranslationStatus status);

    /**
     * Detail 1 review row + i18n map hien tai cua entity (de admin sua).
     */
    TranslationReviewResponse getDetail(Integer reviewId);

    /**
     * Admin sua i18n + duyet → status=APPROVED, reviewed_at=now, reviewed_by=current user.
     */
    TranslationReviewResponse approve(Integer reviewId, UpdateTranslationReviewRequest request, Integer reviewerUserId);

    /**
     * Re-trigger Azure dich (truong hop FAILED hoac admin muon dich lai).
     * Fire event moi → listener pickup → upsert review row tro lai NEEDS_REVIEW.
     */
    void retry(Integer reviewId);

    /** Count pending — dung cho badge sidebar / dashboard. */
    long countNeedsReview(Integer partnerId);
}
