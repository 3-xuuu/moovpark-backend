package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import jakarta.validation.constraints.NotBlank;

/**
 * Payload tạo/sửa khoá học (SYSTEM_ADMIN).
 *
 * <p>WHY field nullable trên UPDATE: service chỉ set field khác null → 1 DTO dùng
 * chung cho cả create lẫn patch, không cần 2 lớp gần giống nhau.</p>
 *
 * <p>{@code slug} để trống khi tạo → service tự slugify từ title.</p>
 */
public record AcademyCourseRequest(
        String slug,
        @NotBlank String title,
        String summary,
        String description,
        String coverImageUrl,
        /** CSV role: "CENTER,TEACHER,PARENT". Null = mọi vai trò. */
        String audienceRoles,
        /** OPEN = ai cũng học; ROLE_LOCKED = chỉ vai trò trong {@code audienceRoles}. */
        AcademyAccessMode accessMode,
        AcademyCourseLevel level,
        Boolean isPublished,
        Boolean isMandatory,
        Integer certificateTemplateId,
        Integer sortOrder
) {
}
