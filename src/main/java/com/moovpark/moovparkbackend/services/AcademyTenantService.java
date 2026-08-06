package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyTenantCourseRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;

import java.util.List;

/**
 * Academy Phase 7 — CENTER/COMPLEX (root tenant) tự soạn khoá đào tạo NỘI BỘ cho
 * nhân sự của chính mình.
 *
 * <p>WHY tách hẳn khỏi {@link AcademyAdminService} (SYSTEM_ADMIN) thay vì thêm
 * tham số scope? Hai bên khác nhau ở đúng chỗ dễ vỡ nhất — quyền sở hữu.
 * {@code AcademyAdminService} không hề kiểm tra "khoá này có phải của tôi
 * không" vì SYSTEM_ADMIN quản lý mọi khoá global. Một service dùng chung sẽ cần
 * cờ boolean rải khắp nơi để bật/tắt check ownership, và một nhánh quên bật cờ
 * là một tenant sửa được khoá của tenant khác.</p>
 *
 * <p>Mọi hàm ở đây tự resolve root tenant từ {@code userId} rồi CHỈ thao tác trên
 * khoá thuộc đúng root đó — không nhận partnerId từ client.</p>
 */
public interface AcademyTenantService {

    List<AcademyCourseResponse> listCourses(Integer userId);

    AcademyCourseResponse getCourse(Integer userId, Integer courseId);

    /** Gate: {@code PlanFeature.TENANT_ACADEMY} — Trial không được dùng tính năng này. */
    AcademyCourseResponse createCourse(Integer userId, AcademyTenantCourseRequest request);

    AcademyCourseResponse updateCourse(Integer userId, Integer courseId, AcademyTenantCourseRequest request);

    AcademyCourseResponse setPublished(Integer userId, Integer courseId, boolean published);

    void deleteCourse(Integer userId, Integer courseId);

    AcademyModuleResponse createModule(Integer userId, AcademyModuleRequest request);

    AcademyModuleResponse updateModule(Integer userId, Integer moduleId, AcademyModuleRequest request);

    void deleteModule(Integer userId, Integer moduleId);

    void reorderModules(Integer userId, AcademyReorderRequest request);

    AcademyLessonResponse createLesson(Integer userId, AcademyLessonRequest request);

    AcademyLessonResponse updateLesson(Integer userId, Integer lessonId, AcademyLessonRequest request);

    void deleteLesson(Integer userId, Integer lessonId);

    void reorderLessons(Integer userId, AcademyReorderRequest request);

    AcademyLessonResponse uploadLessonFile(Integer userId, Integer lessonId,
                                          org.springframework.web.multipart.MultipartFile file);
}
