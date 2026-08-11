package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademyCourseRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyQuizRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizResponse;
import com.moovpark.moovparkbackend.services.AcademyAdminService;
import com.moovpark.moovparkbackend.services.AcademyQuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Soạn thảo nội dung MoovPark Academy — chỉ SYSTEM_ADMIN.
 *
 * <p>WHY vẫn để {@code @PreAuthorize} ở class dù {@code Endpoints.SYSTEM_ADMIN_ROUTES}
 * đã chặn ở SecurityConfig? → Hai lớp phòng thủ: nếu ai đó đổi pattern URL trong
 * SecurityConfig mà quên controller này, annotation vẫn giữ cửa. Đây là đường ghi
 * nội dung công khai — không đáng để phụ thuộc vào một chỗ duy nhất.</p>
 */
@RestController
@RequestMapping("/api/academy/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Academy Admin", description = "Soạn khoá học Academy — [WEB] SYSTEM_ADMIN")
public class AcademyAdminController {

    private final AcademyAdminService academyAdminService;
    private final AcademyQuizService academyQuizService;

    // ──────────────── COURSE ────────────────

    @Operation(summary = "Danh sách khoá học (partnerId rỗng = khoá global của MoovPark)")
    @GetMapping("/courses")
    public ResponseEntity<List<AcademyCourseResponse>> listCourses(
            @RequestParam(required = false) Integer partnerId) {
        return ResponseEntity.ok(academyAdminService.listCourses(partnerId));
    }

    @Operation(summary = "Chi tiết khoá học kèm cây chương/bài")
    @GetMapping("/courses/{id}")
    public ResponseEntity<AcademyCourseResponse> getCourse(@PathVariable Integer id) {
        return ResponseEntity.ok(academyAdminService.getCourse(id));
    }

    @Operation(summary = "Tạo khoá học")
    @PostMapping("/courses")
    public ResponseEntity<AcademyCourseResponse> createCourse(
            @Valid @RequestBody AcademyCourseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyAdminService.createCourse(request));
    }

    @Operation(summary = "Sửa khoá học")
    @PutMapping("/courses/{id}")
    public ResponseEntity<AcademyCourseResponse> updateCourse(
            @PathVariable Integer id, @Valid @RequestBody AcademyCourseRequest request) {
        return ResponseEntity.ok(academyAdminService.updateCourse(id, request));
    }

    @Operation(summary = "Bật/tắt publish khoá học")
    @PatchMapping("/courses/{id}/publish")
    public ResponseEntity<AcademyCourseResponse> setPublished(
            @PathVariable Integer id, @RequestParam boolean published) {
        return ResponseEntity.ok(academyAdminService.setPublished(id, published));
    }

    @Operation(summary = "Xoá khoá học (cascade chương/bài/ghi danh)")
    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(@PathVariable Integer id) {
        academyAdminService.deleteCourse(id);
    }

    @Operation(summary = "Sắp xếp lại thứ tự khoá học")
    @PatchMapping("/courses/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderCourses(@RequestBody AcademyReorderRequest request) {
        academyAdminService.reorderCourses(request);
    }

    // ──────────────── MODULE ────────────────

    @Operation(summary = "Tạo chương")
    @PostMapping("/modules")
    public ResponseEntity<AcademyModuleResponse> createModule(
            @Valid @RequestBody AcademyModuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyAdminService.createModule(request));
    }

    @Operation(summary = "Sửa chương")
    @PutMapping("/modules/{id}")
    public ResponseEntity<AcademyModuleResponse> updateModule(
            @PathVariable Integer id, @Valid @RequestBody AcademyModuleRequest request) {
        return ResponseEntity.ok(academyAdminService.updateModule(id, request));
    }

    @Operation(summary = "Xoá chương")
    @DeleteMapping("/modules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable Integer id) {
        academyAdminService.deleteModule(id);
    }

    @Operation(summary = "Sắp xếp lại chương (gửi cả danh sách trong 1 request)")
    @PatchMapping("/modules/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderModules(@RequestBody AcademyReorderRequest request) {
        academyAdminService.reorderModules(request);
    }

    // ──────────────── LESSON ────────────────

    @Operation(summary = "Tạo bài học")
    @PostMapping("/lessons")
    public ResponseEntity<AcademyLessonResponse> createLesson(
            @Valid @RequestBody AcademyLessonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyAdminService.createLesson(request));
    }

    @Operation(summary = "Sửa bài học")
    @PutMapping("/lessons/{id}")
    public ResponseEntity<AcademyLessonResponse> updateLesson(
            @PathVariable Integer id, @Valid @RequestBody AcademyLessonRequest request) {
        return ResponseEntity.ok(academyAdminService.updateLesson(id, request));
    }

    @Operation(summary = "Xoá bài học")
    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(@PathVariable Integer id) {
        academyAdminService.deleteLesson(id);
    }

    @Operation(summary = "Gắn file PDF/ảnh vào bài học (thay luồng upload của train.moovpark.com)")
    @PostMapping(value = "/lessons/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AcademyLessonResponse> uploadLessonFile(
            @PathVariable Integer id, @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(academyAdminService.uploadLessonFile(id, file));
    }

    @Operation(summary = "Sắp xếp lại bài học trong chương (gửi cả danh sách trong 1 request)")
    @PatchMapping("/lessons/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderLessons(@RequestBody AcademyReorderRequest request) {
        academyAdminService.reorderLessons(request);
    }

    // ──────────────────── QUIZ ────────────────────

    @Operation(summary = "Đọc quiz của 1 bài học KÈM đáp án đúng (null nếu bài chưa có quiz)")
    @GetMapping("/lessons/{lessonId}/quiz")
    public ResponseEntity<AcademyQuizResponse> getQuiz(@PathVariable Integer lessonId) {
        AcademyQuizResponse quiz = academyQuizService.getForAuthoring(lessonId, null);
        return quiz == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(quiz);
    }

    @Operation(summary = "Ghi đè toàn bộ quiz của 1 bài học (tạo mới nếu chưa có)")
    @PutMapping("/lessons/{lessonId}/quiz")
    public ResponseEntity<AcademyQuizResponse> upsertQuiz(
            @PathVariable Integer lessonId, @RequestBody AcademyQuizRequest request) {
        return ResponseEntity.ok(academyQuizService.upsert(lessonId, request));
    }

    @Operation(summary = "Xoá quiz của 1 bài học")
    @DeleteMapping("/lessons/{lessonId}/quiz")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuiz(@PathVariable Integer lessonId) {
        academyQuizService.delete(lessonId);
    }

    // ──────────────────── BÀI THI CUỐI KHOÁ ────────────────────

    @Operation(summary = "Đọc bài thi cuối khoá KÈM đáp án đúng (null nếu khoá chưa có)")
    @GetMapping("/courses/{courseId}/final-exam")
    public ResponseEntity<AcademyQuizResponse> getFinalExam(@PathVariable Integer courseId) {
        AcademyQuizResponse quiz = academyQuizService.getForAuthoringByCourse(courseId, null);
        return quiz == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(quiz);
    }

    @Operation(summary = "Ghi đè toàn bộ bài thi cuối khoá (tạo mới nếu chưa có)")
    @PutMapping("/courses/{courseId}/final-exam")
    public ResponseEntity<AcademyQuizResponse> upsertFinalExam(
            @PathVariable Integer courseId, @RequestBody AcademyQuizRequest request) {
        return ResponseEntity.ok(academyQuizService.upsertForCourse(courseId, request));
    }

    @Operation(summary = "Xoá bài thi cuối khoá")
    @DeleteMapping("/courses/{courseId}/final-exam")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFinalExam(@PathVariable Integer courseId) {
        academyQuizService.deleteForCourse(courseId);
    }
}
