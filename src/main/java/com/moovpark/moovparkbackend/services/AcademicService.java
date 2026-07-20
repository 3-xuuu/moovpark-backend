package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademicRequests.*;
import com.moovpark.moovparkbackend.dto.response.AcademicResponses.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AcademicService {

    // --- Programs ---
    List<ProgramSummary> getPrograms(Integer partnerId);
    ProgramDetail getProgram(Integer id, Integer partnerId);

    // --- Teacher-scoped reads (membership thuần, không cascade cha→con) ---
    // partnerIds = {rootTenantId} ∪ zone teacher ACTIVE-assigned. Xem AcademicScopeResolver.
    List<ProgramSummary> getProgramsInScope(List<Integer> partnerIds);
    ProgramDetail getProgramInScope(Integer id, List<Integer> partnerIds);
    List<CourseSummary> getCoursesInScope(Integer programId, List<Integer> partnerIds);
    CourseDetail getCourseInScope(Integer id, List<Integer> partnerIds);
    ProgramSummary createProgram(CreateProgramRequest request, MultipartFile image, Integer partnerId);
    ProgramSummary updateProgram(Integer id, UpdateProgramRequest request, MultipartFile image, Integer partnerId);
    void deleteProgram(Integer id, Integer partnerId);

    /**
     * Nhân bản chương trình KÈM toàn bộ khóa học + bài học bên dưới.
     *
     * <p>WHY cần: chuỗi mở trung tâm mới hoặc mở khóa kỳ sau thường chỉ cần bản sao của
     * cây có sẵn rồi sửa vài chỗ. Không có nút này thì lựa chọn duy nhất là nhập tay lại
     * từ đầu (hoặc export ra Excel rồi import ngược lại) cho dữ liệu vốn đã nằm sẵn trong DB.</p>
     *
     * <p>KHÔNG sao chép: file giáo trình đính kèm của khóa và attachment của bài học —
     * bản sao dùng CHUNG đường dẫn file sẽ khiến xoá bản này làm hỏng bản kia. Ảnh bìa
     * chương trình thì chỉ là URL hiển thị nên sao chép an toàn.</p>
     */
    ProgramSummary cloneProgram(Integer id, CloneProgramRequest request, Integer partnerId);

    // --- Courses ---
    List<CourseSummary> getCourses(Integer programId, Integer partnerId);
    CourseDetail getCourse(Integer id, Integer partnerId);

    /** Flat list TẤT CẢ course trong scope partner (dropdown tạo lịch). Mirror scope của class. */
    List<CourseSummary> getAllCourses(Integer partnerId);
    List<CourseSummary> getAllCoursesInScope(List<Integer> partnerIds);
    CourseSummary createCourse(CreateCourseRequest request, MultipartFile file, Integer partnerId);
    CourseSummary updateCourse(Integer id, UpdateCourseRequest request, MultipartFile file, Integer partnerId);
    void deleteCourse(Integer id, Integer partnerId);

    /**
     * Nhân bản 1 khóa học KÈM toàn bộ bài học. Cho phép đổ sang chương trình khác
     * ({@code targetProgramId}) — dùng khi tái sử dụng giáo trình giữa các chương trình.
     *
     * <p>KHÔNG sao chép file giáo trình đính kèm — xem lý do ở {@link #cloneProgram}.</p>
     */
    CourseSummary cloneCourse(Integer id, CloneCourseRequest request, Integer partnerId);

    // --- Lessons ---
    List<LessonSummary> getLessons(Integer courseId);
    LessonDetail getLesson(Integer id);
    LessonSummary createLesson(Integer courseId, CreateLessonRequest request);
    LessonSummary updateLesson(Integer id, UpdateLessonRequest request);
    void deleteLesson(Integer id);

    // --- Lesson Attachments ---
    List<AttachmentResponse> getLessonAttachments(Integer lessonId);
    AttachmentResponse addLessonAttachment(Integer lessonId, MultipartFile file, String description);
    void deleteLessonAttachment(Integer attachmentId);
}
