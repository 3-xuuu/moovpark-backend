package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.TranslationJob;
import com.moovpark.moovparkbackend.models.enums.TranslationJobStatus;

import java.time.LocalDateTime;

/**
 * Tiến độ một job dịch cho FE poll. {@code done + failed} chạy tới {@code total}; job kết thúc khi status không còn
 * QUEUED/RUNNING. {@code error} là lý do hỏng đầu tiên (nếu có), đủ để admin biết có nên bấm lại.
 */
public record TranslationJobResponse(
        Integer id,
        Integer partnerId,
        String targetLang,
        String entityType,
        Integer entityId,
        String fieldName,
        TranslationJobStatus status,
        int total,
        int done,
        int failed,
        String error,
        LocalDateTime createdAt,
        LocalDateTime finishedAt
) {
    public static TranslationJobResponse from(TranslationJob job) {
        return new TranslationJobResponse(job.getId(), job.getPartnerId(), job.getTargetLang(), job.getEntityType(),
                job.getEntityId(), job.getFieldName(), job.getStatus(), job.getTotal(), job.getDone(), job.getFailed(),
                job.getError(), job.getCreatedAt(), job.getFinishedAt());
    }
}
