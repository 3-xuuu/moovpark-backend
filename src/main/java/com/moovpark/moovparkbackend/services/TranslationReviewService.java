package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.UpdateTranslationReviewRequest;
import com.moovpark.moovparkbackend.dto.response.TranslationJobResponse;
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
     * Dịch lại MỘT hàng (hàng FAILED cũ, hoặc admin muốn dịch lại): chạy job dịch cho đúng field đó, sang mọi ngôn ngữ đang
     * thiếu hoặc lỗi thời. Chạy nền; FE poll {@code GET /api/translation-jobs/{id}}.
     *
     * @param scopePartnerId node của người gọi (null = SYSTEM_ADMIN). Job khoá theo phạm vi này để không chạy song song
     *                       với job cả site của cùng tenant (hai job ghi cùng cột i18n sẽ làm mất bản dịch của nhau).
     * @param userId         người bấm; trở thành người "nộp" nếu hàng chưa có ai
     */
    TranslationJobResponse retry(Integer reviewId, Integer scopePartnerId, Integer userId);

    /** Count pending — dung cho badge sidebar / dashboard. */
    long countNeedsReview(Integer partnerId);
}
