package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.TranslationJobResponse;
import com.moovpark.moovparkbackend.dto.response.TranslationStatusResponse;

/**
 * Dịch nội dung theo yêu cầu: admin bấm một ngôn ngữ → job chạy nền dịch mọi field còn thiếu/lỗi thời của phạm vi.
 *
 * <p>{@code partnerId} khác null = nội dung một tenant (cả chi nhánh); null = nội dung hệ thống (Academy, gói dịch vụ).
 * Việc phân quyền (ai được dịch phạm vi nào) do controller quyết định; service tin giá trị được truyền vào.</p>
 */
public interface TranslationJobService {

    TranslationStatusResponse status(Integer partnerId);

    /**
     * Dịch cả phạm vi sang một ngôn ngữ, chạy nền. Tenant: ngôn ngữ được tự bật nếu chưa bật.
     *
     * @throws com.moovpark.moovparkbackend.exceptions.ConflictException (409) nếu phạm vi đang có job chạy
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException (400) nếu ngôn ngữ không hỗ trợ hoặc là ngôn ngữ nguồn
     */
    TranslationJobResponse start(Integer partnerId, String targetLang, Integer userId);

    /** Dịch lại MỘT field sang mọi ngôn ngữ đang thiếu/lỗi thời (nút "Dịch lại" ở trang duyệt). Cùng ngoại lệ với {@link #start}. */
    TranslationJobResponse startForField(Integer partnerId, String entityType, Integer entityId, String fieldName, Integer userId);

    /** @throws com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException nếu không có job */
    TranslationJobResponse get(Integer jobId);
}
