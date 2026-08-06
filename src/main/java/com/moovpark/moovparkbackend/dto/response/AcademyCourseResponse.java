package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;

import java.util.List;

/**
 * Khoá học trả về client.
 *
 * <p>{@code modules} null ở ngữ cảnh danh sách (catalog), có giá trị ở ngữ cảnh
 * chi tiết — tránh kéo cả cây bài học cho mỗi card trong lưới.</p>
 */
public record AcademyCourseResponse(
        Integer id,
        String slug,
        String title,
        String summary,
        String description,
        String coverImageUrl,
        /** CSV role, FE tự split để render chip. */
        String audienceRoles,
        AcademyCourseLevel level,
        String sourceLang,
        Integer partnerId,
        Boolean isPublished,
        Boolean isMandatory,
        Integer estimatedMin,
        Integer lessonCount,
        Integer certificateTemplateId,
        Integer sortOrder,
        List<AcademyModuleResponse> modules
) {
}
