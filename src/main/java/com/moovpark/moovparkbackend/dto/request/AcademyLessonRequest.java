package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import jakarta.validation.constraints.NotBlank;

/**
 * Payload tạo/sửa bài học. {@code moduleId} chỉ bắt buộc khi tạo.
 *
 * <p>{@code practicePath} là path TƯƠNG ĐỐI trong dashboard (vd
 * {@code /admin/classes}) — FE tự ghép host theo môi trường.</p>
 */
public record AcademyLessonRequest(
        Integer moduleId,
        String slug,
        @NotBlank String title,
        AcademyLessonType lessonType,
        String contentHtml,
        String videoUrl,
        Integer attachmentId,
        String practicePath,
        String practiceLabel,
        AcademyLessonAccessPolicy accessPolicy,
        String requiredCapabilities,
        Integer durationSec,
        Boolean isFreePreview,
        Integer sortOrder
) {
}
