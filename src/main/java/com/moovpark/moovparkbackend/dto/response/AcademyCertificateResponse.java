package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;

/**
 * Chứng chỉ đã cấp.
 *
 * <p>{@code recipientName}/{@code courseTitle} là SNAPSHOT tại thời điểm cấp,
 * không phải giá trị hiện tại của user/khoá.</p>
 */
public record AcademyCertificateResponse(
        Integer id,
        Integer courseId,
        String courseSlug,
        String certificateNo,
        String recipientName,
        String courseTitle,
        LocalDateTime issuedAt,
        /** Null nếu khoá không có bài thi cuối khoá. */
        Integer finalScore
) {
}
