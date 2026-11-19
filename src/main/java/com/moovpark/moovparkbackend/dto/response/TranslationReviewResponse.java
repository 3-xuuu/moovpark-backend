package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TranslationStatus;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO tra ve cho admin trang Translation Review.
 *
 * @param i18n       map lang code → text DANG HIEN THI (lay tu entity goc khi GET).
 *                   FE render thanh form → admin sua → submit lai map nay.
 * @param draftI18n  ban dich may CHO DUYET, chi co khi tenant bat cong duyet
 *                   ({@code Partner.requireTranslationApproval}). Null = khong co gi cho.
 *                   FE dung de hien 2 cot: dang hien thi vs cho duyet.
 */
public record TranslationReviewResponse(
        Integer id,
        String entityType,
        Integer entityId,
        String fieldName,
        Integer partnerId,
        String sourceLang,
        String sourceText,
        TranslationStatus status,
        LocalDateTime createdAt,
        LocalDateTime reviewedAt,
        Integer reviewedBy,
        String rejectionReason,
        Map<String, String> i18n,
        Map<String, String> draftI18n
) {

    /** One decision in the review history (TC-F-10). */
    public record Version(
            Long id,
            String status,
            Map<String, String> i18n,
            String rejectionReason,
            Integer reviewedBy,
            LocalDateTime createdAt
    ) {}
}
