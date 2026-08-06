package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.services.AcademyPublicService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Mặt public của academy.moovpark.com — catalog + landing khoá + bài xem thử.
 * KHÔNG yêu cầu đăng nhập (permitAll ở {@code Endpoints.PUBLIC_GET_ENDPOINTS}).
 *
 * <p>WHY nhận {@code lang} qua query PARAM thay vì chỉ dựa {@code Accept-Language}?
 * Trang này còn được Next.js fetch ở server (cho SEO/metadata), nơi header trình
 * duyệt thật không có ý nghĩa — phải truyền tường minh từ URL. Header vẫn được
 * đọc làm fallback cho request thẳng từ trình duyệt (không qua Next.js).</p>
 */
@RestController
@RequestMapping("/api/public/academy")
@RequiredArgsConstructor
@Tag(name = "Academy Public", description = "Catalog + landing công khai — academy.moovpark.com")
public class PublicAcademyController {

    private final AcademyPublicService academyPublicService;

    @Operation(summary = "[PUBLIC] Catalog khoá đã publish, lọc theo vai trò/cấp độ")
    @GetMapping("/courses")
    public ResponseEntity<List<AcademyCourseResponse>> catalog(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return ResponseEntity.ok(
                academyPublicService.listCatalog(role, level, resolveLang(lang, acceptLanguage)));
    }

    @Operation(summary = "[PUBLIC] Landing khoá: mô tả + mục lục (bài không xem thử bị khoá)")
    @GetMapping("/courses/{slug}")
    public ResponseEntity<AcademyCourseResponse> landing(
            @PathVariable String slug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return ResponseEntity.ok(
                academyPublicService.getCourseLanding(slug, resolveLang(lang, acceptLanguage)));
    }

    @Operation(summary = "[PUBLIC] Nội dung bài — CHỈ khi bài được đánh dấu xem thử")
    @GetMapping("/courses/{courseSlug}/lessons/{lessonSlug}")
    public ResponseEntity<AcademyLessonResponse> freePreviewLesson(
            @PathVariable String courseSlug,
            @PathVariable String lessonSlug,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return ResponseEntity.ok(academyPublicService.getFreePreviewLesson(
                courseSlug, lessonSlug, resolveLang(lang, acceptLanguage)));
    }

    private String resolveLang(String lang, String acceptLanguage) {
        return (lang != null && !lang.isBlank()) ? lang : LocalizationHelper.resolveLang(acceptLanguage);
    }
}
