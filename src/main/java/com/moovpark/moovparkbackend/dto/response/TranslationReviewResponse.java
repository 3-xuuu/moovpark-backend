package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.TranslationStatus;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * DTO tra ve cho admin trang Translation Review.
 *
 * @param i18n  map lang code → text hien tai (lay tu entity goc khi GET).
 *              FE render thanh form 6 input → admin sua → submit lai map nay.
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
        Map<String, String> i18n
) {}
