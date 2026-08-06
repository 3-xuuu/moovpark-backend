package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;

/**
 * 1 gợi ý bài học liên quan tới màn hình dashboard đang mở.
 *
 * <p>Sinh ra từ {@code AcademyLesson.practicePath} — người soạn khoá đã gắn mỗi
 * bài với đúng màn hình nó dạy ("Thực hành ngay"), nên tái dùng chính dữ liệu đó
 * để trả lời chiều ngược lại: "đang đứng ở màn này, có bài nào dạy không".</p>
 */
public record AcademyHelpResponse(
        String courseSlug,
        String courseTitle,
        String lessonSlug,
        String lessonTitle,
        AcademyLessonType lessonType,
        Integer durationSec
) {
}
