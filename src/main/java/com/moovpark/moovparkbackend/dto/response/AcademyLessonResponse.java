package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;

/**
 * Bài học trả về client.
 *
 * <p>WHY {@code contentHtml} có thể null trong cùng một DTO?
 * → Mục lục khoá (curriculum) chỉ cần tiêu đề + loại + thời lượng; trả kèm body
 * của mọi bài sẽ phình response và LỘ nội dung trả phí. Service để null ở ngữ
 * cảnh danh sách và điền ở ngữ cảnh xem bài. Một DTO, hai mức chi tiết — client
 * không phải phân biệt hai kiểu.</p>
 */
public record AcademyLessonResponse(
        Integer id,
        Integer moduleId,
        String slug,
        String title,
        AcademyLessonType lessonType,
        String contentHtml,
        String videoUrl,
        Integer attachmentId,
        String attachmentUrl,
        String practicePath,
        String practiceLabel,
        AcademyLessonAccessPolicy accessPolicy,
        String requiredCapabilities,
        Integer durationSec,
        Boolean isFreePreview,
        Integer sortOrder,
        /** Chỉ có nghĩa khi người dùng đã đăng nhập + ghi danh; null ở ngữ cảnh public. */
        Boolean completed,
        /** Server-side lesson entitlement result; locked responses never contain body/video/file URLs. */
        Boolean locked,
        /** Stable machine code: ROLE, PLAN, ROOT_TYPE, or CAPABILITY. */
        String lockReason
) {
}
