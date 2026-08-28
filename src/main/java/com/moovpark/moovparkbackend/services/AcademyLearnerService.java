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

    /**
     * Khoá người học được phép học + khoá đã ghi danh, kèm tiến độ.
     *
     * <p>WHY không còn tham số {@code role}? → Controller từng truyền một vai trò
     * lấy tuỳ ý từ {@code Set} của user; với người kiêm nhiệm thì kết quả đổi giữa
     * hai lần gọi. Vai trò giờ do {@code AcademyAudienceResolver} suy từ hồ sơ,
     * dùng CHUNG với cổng kiểm quyền — danh sách hiện ra và khoá mở được luôn
     * khớp nhau.</p>
     */
    List<AcademyLearnerCourseResponse> listMyCourses(Integer userId, String lang);

    /** Chi tiết khoá + cây chương/bài (KHÔNG kèm nội dung bài), đánh dấu bài đã xong. */
    AcademyCourseResponse getCourse(String slug, Integer userId, String lang);

    /**
     * Nội dung đầy đủ 1 bài. Tự ghi danh nếu người học chưa ghi danh — mở bài đã
     * là hành vi thể hiện ý định học, bắt bấm thêm nút "Đăng ký" chỉ tạo ma sát.
     */
    AcademyLessonResponse getLesson(String courseSlug, String lessonSlug, Integer userId, String lang);

    AcademyEnrollmentResponse enroll(Integer courseId, Integer userId);

    /**
     * Tick hoàn thành → tính lại % → đóng khoá khi đủ 100%.
     *
     * <p>Từ chối bài loại QUIZ — bài kiểm tra chỉ được đánh dấu xong qua
     * {@link #completeQuizLesson}, gọi từ {@code AcademyQuizServiceImpl} khi chấm
     * đạt. Thiếu chặn này thì người học gọi thẳng endpoint này để bỏ qua bài kiểm
     * tra, có chứng chỉ mà chưa từng làm bài.</p>
     */
    AcademyEnrollmentResponse completeLesson(Integer lessonId, Integer userId);

    /**
     * Đường tick hoàn thành DÀNH RIÊNG cho bài QUIZ — không expose qua controller,
     * chỉ {@code AcademyQuizServiceImpl.submit()} gọi sau khi chấm điểm server-side
     * và xác nhận {@code passed = true}.
     */
    AcademyEnrollmentResponse completeQuizLesson(Integer lessonId, Integer userId);

    /**
     * Chấm lại điều kiện hoàn thành khoá — gọi từ {@code AcademyQuizServiceImpl}
     * sau khi người học đạt bài thi CUỐI KHOÁ. Bài thi này không gắn bài học nào
     * nên không có "tick" nào để kích hoạt lại {@code recalcProgress}; đây là lối
     * duy nhất để enrollment chuyển COMPLETED trong trường hợp mọi bài học đã
     * 100% từ trước nhưng còn thiếu đúng điều kiện bài thi.
     */
    AcademyEnrollmentResponse recheckCourseCompletion(Integer courseId, Integer userId);

    /** Bỏ tick hoàn thành (người học bấm nhầm). */
    AcademyEnrollmentResponse uncompleteLesson(Integer lessonId, Integer userId);

    /** Ghi số giây đã xem — FE throttle 15s/lần, không gọi mỗi tick video. */
    void trackWatched(Integer lessonId, Integer userId, Integer watchedSec);

    /**
     * Ném {@code ResourceNotFoundException} nếu người học không được truy cập khoá
     * (khoá chưa publish, khoá riêng của tenant khác, hoặc khoá nội bộ mà người học
     * là phụ huynh — người ngoài tổ chức).
     *
     * <p>Tồn tại để {@code AcademyQuizServiceImpl} dùng chung ĐÚNG một bộ quy tắc
     * với luồng đọc bài. Nhân đôi logic sang service quiz là cách chắc chắn để hai
     * bản lệch nhau, và bản bị quên sẽ là bản hở.</p>
     */
    void assertCourseAccessible(Integer courseId, Integer userId);

    /** Same non-disclosure guard as course access, extended with lesson plan/capability policy. */
    void assertLessonAccessible(Integer lessonId, Integer userId);
}
