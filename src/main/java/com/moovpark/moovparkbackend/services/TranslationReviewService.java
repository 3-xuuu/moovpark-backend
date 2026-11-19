package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationReviewResponse;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TranslationReviewService {

    /**
     * @deprecated Use {@link #pageReviews}.
     * @param partnerId  null → SYSTEM_ADMIN view all; non-null → tenant scope.
     * @param status     null → all statuses; non-null → filter cu the.
     */
    @Deprecated
    List<TranslationReviewResponse> list(Integer partnerId, TranslationStatus status);

    /**
     * Paginated + searchable.
     * @param search empty → no filter; match sourceText/entityType/fieldName/entityId.
     */
    Page<TranslationReviewResponse> pageReviews(
            Integer partnerId, TranslationStatus status, String search, Pageable pageable);

    /**
     * Detail 1 review row + i18n map hien tai cua entity (de admin sua).
     */
    TranslationReviewResponse getDetail(Integer reviewId);

    /**
     * Partner của từng review row, theo đúng thứ tự id gửi vào (1 câu cho cả lô).
     * Id không tồn tại → lỗi "not found" như {@link #getDetail}.
     */
    List<Integer> partnerIdsOf(List<Integer> reviewIds);

    /**
     * Admin sua i18n + duyet → status=APPROVED, reviewed_at=now, reviewed_by=current user.
     *
     * <p>Body rong duoc phep khi tenant bat cong duyet: khi do lay thang ban nhap
     * ({@code draftI18n}) lam ban duyet.</p>
     */
    TranslationReviewResponse approve(Integer reviewId, UpdateTranslationReviewRequest request, Integer reviewerUserId);

    /** Reject a draft with a reason (TC-F-10). */
    TranslationReviewResponse reject(Integer reviewId, String reason, Integer reviewerUserId);

    /** Decision history, newest first (TC-F-10). */
    List<TranslationReviewResponse.Version> history(Integer reviewId);

    /**
     * Duyet hang loat, nhan y nguyen ban dich may. Tra ve so hang thuc su duoc duyet.
     */
    int approveAll(List<Integer> reviewIds, Integer reviewerUserId);

    /**
     * Re-trigger Azure dich (truong hop FAILED hoac admin muon dich lai).
     * Fire event moi → listener pickup → upsert review row tro lai NEEDS_REVIEW.
     */
    void retry(Integer reviewId);

    /**
     * Dich bo sung cho tenant sau khi ho bat them ngon ngu. Quet truc tiep cac bang noi
     * dung (khong phu thuoc translation_reviews); listener chi dich ngon ngu con thieu.
     */
    int backfillForTenant(Integer partnerId);

    /** Count pending — dung cho badge sidebar / dashboard. */
    long countNeedsReview(Integer partnerId);
}
