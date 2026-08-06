package com.moovpark.moovparkbackend.dto.response;

import java.util.List;

/** Chương + danh sách bài đã sắp xếp. */
public record AcademyModuleResponse(
        Integer id,
        Integer courseId,
        String title,
        Integer sortOrder,
        List<AcademyLessonResponse> lessons
) {
}
