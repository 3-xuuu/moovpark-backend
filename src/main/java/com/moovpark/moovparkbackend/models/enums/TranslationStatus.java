package com.moovpark.moovparkbackend.models.enums;

/**
 * Trang thai 1 ban dich i18n trong workflow review.
 *
 * WHY tach review state khoi entity goc?
 *   → Entity (Partner/Event/Faq...) chi luu source + i18n cache (Map). Status review
 *     thuoc workflow translation, khong phai data domain → tach ra TranslationReview
 *     row de tranh bloat schema 10+ entity.
 *
 * Flow:
 *   PENDING       → vua publish event, Azure chua chay xong
 *   NEEDS_REVIEW  → Azure dich xong, cho admin xem va sua
 *   APPROVED      → admin da duyet (co the da edit)
 *   FAILED        → Azure tra empty/loi → admin retry hoac sua tay
 */
public enum TranslationStatus {
    PENDING,
    NEEDS_REVIEW,
    APPROVED,
    REJECTED,
    FAILED
}
