package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyEnrollmentResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLearnerCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;

import java.util.List;

/**
 * Phía người học của Academy — đọc khoá đã publish, ghi danh, ghi tiến độ.
 *
 * <p>WHY mọi hàm đều nhận {@code userId} từ controller thay vì tự đọc
 * SecurityContext? → Service không phụ thuộc web layer, test được bằng unit test
 * thuần. Controller là chỗ duy nhất biết tới {@code @AuthenticationPrincipal}.</p>
 */
public interface AcademyLearnerService {

    /** Khoá gợi ý theo vai trò + khoá đã ghi danh, kèm tiến độ. */
    List<AcademyLearnerCourseResponse> listMyCourses(Integer userId, String role, String lang);

    /** Chi tiết khoá + cây chương/bài (KHÔNG kèm nội dung bài), đánh dấu bài đã xong. */
    AcademyCourseResponse getCourse(String slug, Integer userId, String lang);

    /**
     * Nội dung đầy đủ 1 bài. Tự ghi danh nếu người học chưa ghi danh — mở bài đã
     * là hành vi thể hiện ý định học, bắt bấm thêm nút "Đăng ký" chỉ tạo ma sát.
     */
    AcademyLessonResponse getLesson(String courseSlug, String lessonSlug, Integer userId, String lang);

    AcademyEnrollmentResponse enroll(Integer courseId, Integer userId);

    /** Tick hoàn thành → tính lại % → đóng khoá khi đủ 100%. */
    AcademyEnrollmentResponse completeLesson(Integer lessonId, Integer userId);

    /** Bỏ tick hoàn thành (người học bấm nhầm). */
    AcademyEnrollmentResponse uncompleteLesson(Integer lessonId, Integer userId);

    /** Ghi số giây đã xem — FE throttle 15s/lần, không gọi mỗi tick video. */
    void trackWatched(Integer lessonId, Integer userId, Integer watchedSec);
}
