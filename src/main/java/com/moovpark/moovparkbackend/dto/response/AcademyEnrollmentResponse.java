package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AcademyEnrollmentStatus;

/**
 * Tiến độ của người học trên 1 khoá.
 *
 * <p>WHY trả kèm {@code lastLessonSlug} chứ không chỉ id?
 * → Màn "Học của tôi" cần dựng thẳng link "Tiếp tục học"
 * {@code /course/{courseSlug}/lesson/{lessonSlug}}. Chỉ có id thì FE phải gọi
 * thêm một vòng để đổi id ra slug — một request thừa cho mỗi thẻ khoá học.</p>
 */
public record AcademyEnrollmentResponse(
        Integer courseId,
        AcademyEnrollmentStatus status,
        Integer progressPct,
        Integer completedLessons,
        Integer totalLessons,
        Integer lastLessonId,
        String lastLessonSlug
) {
}
