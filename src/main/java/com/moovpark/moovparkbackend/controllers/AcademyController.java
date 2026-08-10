package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademyQuizAttemptRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCertificateResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyEnrollmentResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyHelpResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLearnerCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizAttemptResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyQuizResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.AcademyCertificateService;
import com.moovpark.moovparkbackend.services.AcademyHelpService;
import com.moovpark.moovparkbackend.services.AcademyLearnerService;
import com.moovpark.moovparkbackend.services.AcademyQuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Phía người học của academy.moovpark.com — yêu cầu đăng nhập.
 *
 * <p>WHY nhận {@code lang} qua query param chứ không đọc {@code Accept-Language}?
 * → apiClient của moovpark-web KHÔNG forward header đó (gotcha đã trả giá ở luồng
 * import). Truyền tường minh là hợp đồng duy nhất không im lặng sai.</p>
 */
@RestController
@RequestMapping("/api/academy")
@RequiredArgsConstructor
@Tag(name = "Academy", description = "Người học — [WEB] academy.moovpark.com")
public class AcademyController {

    private final AcademyLearnerService academyLearnerService;
    private final AcademyQuizService academyQuizService;
    private final AcademyCertificateService academyCertificateService;
    private final AcademyHelpService academyHelpService;

    @Operation(summary = "Khoá gợi ý theo vai trò + khoá đã ghi danh, kèm tiến độ")
    @GetMapping("/my-courses")
    public ResponseEntity<List<AcademyLearnerCourseResponse>> myCourses(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(
                academyLearnerService.listMyCourses(user.getId(), primaryRole(user), lang));
    }

    @Operation(summary = "Chi tiết khoá + mục lục (không kèm nội dung bài)")
    @GetMapping("/courses/{slug}")
    public ResponseEntity<AcademyCourseResponse> getCourse(
            @PathVariable String slug,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(academyLearnerService.getCourse(slug, user.getId(), lang));
    }

    @Operation(summary = "Nội dung đầy đủ 1 bài (tự ghi danh nếu chưa)")
    @GetMapping("/courses/{courseSlug}/lessons/{lessonSlug}")
    public ResponseEntity<AcademyLessonResponse> getLesson(
            @PathVariable String courseSlug,
            @PathVariable String lessonSlug,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(
                academyLearnerService.getLesson(courseSlug, lessonSlug, user.getId(), lang));
    }

    @Operation(summary = "Ghi danh khoá học (idempotent)")
    @PostMapping("/courses/{id}/enroll")
    public ResponseEntity<AcademyEnrollmentResponse> enroll(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyLearnerService.enroll(id, user.getId()));
    }

    @Operation(summary = "Đánh dấu hoàn thành 1 bài")
    @PostMapping("/lessons/{id}/complete")
    public ResponseEntity<AcademyEnrollmentResponse> complete(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyLearnerService.completeLesson(id, user.getId()));
    }

    @Operation(summary = "Bỏ đánh dấu hoàn thành")
    @DeleteMapping("/lessons/{id}/complete")
    public ResponseEntity<AcademyEnrollmentResponse> uncomplete(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyLearnerService.uncompleteLesson(id, user.getId()));
    }

    @Operation(summary = "Ghi số giây đã xem (FE throttle 15s/lần)")
    @PatchMapping("/lessons/{id}/watched")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void watched(@PathVariable Integer id,
                        @AuthenticationPrincipal User user,
                        @RequestBody Map<String, Integer> body) {
        academyLearnerService.trackWatched(id, user.getId(), body.get("watchedSec"));
    }

    // ──────────────────── QUIZ ────────────────────

    @Operation(summary = "Đọc quiz để làm bài (KHÔNG kèm đáp án đúng)")
    @GetMapping("/lessons/{lessonId}/quiz")
    public ResponseEntity<AcademyQuizResponse> getQuiz(
            @PathVariable Integer lessonId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(academyQuizService.getForLearner(lessonId, user.getId(), lang));
    }

    @Operation(summary = "Nộp bài — chấm ở server, đạt thì tự tick hoàn thành bài học")
    @PostMapping("/lessons/{lessonId}/quiz/attempts")
    public ResponseEntity<AcademyQuizAttemptResponse> submitQuiz(
            @PathVariable Integer lessonId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang,
            @RequestBody AcademyQuizAttemptRequest request) {
        return ResponseEntity.ok(academyQuizService.submit(lessonId, user.getId(), request, lang));
    }

    // ──────────────────── BÀI THI CUỐI KHOÁ ────────────────────

    @Operation(summary = "Đọc bài thi cuối khoá để làm bài (KHÔNG kèm đáp án đúng)")
    @GetMapping("/courses/{courseId}/final-exam")
    public ResponseEntity<AcademyQuizResponse> getFinalExam(
            @PathVariable Integer courseId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(academyQuizService.getFinalExamForLearner(courseId, user.getId(), lang));
    }

    @Operation(summary = "Nộp bài thi cuối khoá — chấm ở server, đạt thì chấm lại điều kiện hoàn thành khoá")
    @PostMapping("/courses/{courseId}/final-exam/attempts")
    public ResponseEntity<AcademyQuizAttemptResponse> submitFinalExam(
            @PathVariable Integer courseId,
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String lang,
            @RequestBody AcademyQuizAttemptRequest request) {
        return ResponseEntity.ok(academyQuizService.submitFinalExam(courseId, user.getId(), request, lang));
    }

    // ──────────────────── CERTIFICATE ────────────────────

    @Operation(summary = "Chứng chỉ đã đạt của người dùng hiện tại")
    @GetMapping("/certificates")
    public ResponseEntity<List<AcademyCertificateResponse>> myCertificates(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyCertificateService.listMine(user.getId()));
    }

    @Operation(summary = "Tải PDF chứng chỉ")
    @GetMapping(value = "/certificates/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> certificatePdf(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        byte[] pdf = academyCertificateService.renderPdf(id, user.getId());
        return ResponseEntity.ok()
                .header("Content-Disposition", "inline; filename=\"certificate-" + id + ".pdf\"")
                .body(pdf);
    }

    // ──────────────────── CONTEXTUAL HELP ────────────────────

    @Operation(summary = "Bài học liên quan tới màn hình dashboard đang mở (widget \"?\")")
    @GetMapping("/help")
    public ResponseEntity<List<AcademyHelpResponse>> help(
            @RequestParam String path,
            @RequestParam(required = false) String lang) {
        return ResponseEntity.ok(academyHelpService.findRelevant(path, lang));
    }

    /**
     * Vai trò dùng để lọc khoá gợi ý.
     *
     * <p>WHY lấy role ĐẦU TIÊN thay vì thử khớp mọi role? → Đây chỉ là gợi ý hiển
     * thị, không phải phân quyền. Người dùng vẫn mở được mọi khoá đã publish qua
     * URL; lọc sai chỉ làm danh sách gợi ý kém hợp lý, không hở bảo mật.</p>
     */
    private String primaryRole(User user) {
        return user.getRoles().stream().findFirst().map(UserRole::name).orElse(null);
    }
}
