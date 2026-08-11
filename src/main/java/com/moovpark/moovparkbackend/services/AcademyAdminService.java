package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademyCourseRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;

import java.util.List;

/**
 * Soạn thảo nội dung Academy — dành cho SYSTEM_ADMIN.
 *
 * <p>WHY tách khỏi service dành cho người học?
 * → Hai bên đọc cùng bảng nhưng khác hoàn toàn về quyền và hình dạng dữ liệu:
 * bên soạn thảo thấy cả khoá chưa publish và luôn trả nội dung nguồn (không
 * localize); bên học chỉ thấy khoá đã publish, có tiến độ, và được localize theo
 * ngôn ngữ người xem. Gộp một service sẽ đẻ ra cờ boolean khắp nơi.</p>
 */
public interface AcademyAdminService {

    /** @param partnerId null = khoá global của MoovPark; có giá trị = khoá riêng tenant. */
    List<AcademyCourseResponse> listCourses(Integer partnerId);

    /** Chi tiết kèm cây chương/bài (nội dung nguồn, chưa localize). */
    AcademyCourseResponse getCourse(Integer id);

    AcademyCourseResponse createCourse(AcademyCourseRequest request);

    AcademyCourseResponse updateCourse(Integer id, AcademyCourseRequest request);

    AcademyCourseResponse setPublished(Integer id, boolean published);

    void deleteCourse(Integer id);

    /**
     * Sắp xếp lại danh sách khoá trong 1 transaction — mirror {@link #reorderModules}.
     *
     * <p>WHY 1 request chứa cả danh sách thay vì PATCH từng khoá? Kéo một khoá lên
     * đầu làm đổi sortOrder của mọi khoá phía sau; N request riêng lẻ sẽ để lại
     * thứ tự sai giữa chừng nếu một request rớt giữa chừng.</p>
     */
    void reorderCourses(AcademyReorderRequest request);

    AcademyModuleResponse createModule(AcademyModuleRequest request);

    AcademyModuleResponse updateModule(Integer id, AcademyModuleRequest request);

    void deleteModule(Integer id);

    /** Sắp xếp lại toàn bộ chương của 1 khoá trong 1 transaction. */
    void reorderModules(AcademyReorderRequest request);

    AcademyLessonResponse createLesson(AcademyLessonRequest request);

    AcademyLessonResponse updateLesson(Integer id, AcademyLessonRequest request);

    void deleteLesson(Integer id);

    /**
     * Gắn file (PDF/ảnh) vào bài học — thay chỗ cho luồng upload của
     * train.moovpark.com.
     *
     * <p>File cũ của bài (nếu có) bị xoá khỏi storage: mỗi bài chỉ giữ 1 file, giữ
     * lại bản cũ chỉ tạo rác không ai tham chiếu tới.</p>
     */
    AcademyLessonResponse uploadLessonFile(Integer lessonId, org.springframework.web.multipart.MultipartFile file);

    /** Sắp xếp lại toàn bộ bài của 1 chương trong 1 transaction. */
    void reorderLessons(AcademyReorderRequest request);
}
