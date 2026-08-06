package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AcademyLessonRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyModuleRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyReorderRequest;
import com.moovpark.moovparkbackend.dto.request.AcademyTenantCourseRequest;
import com.moovpark.moovparkbackend.dto.response.AcademyCourseResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyLessonResponse;
import com.moovpark.moovparkbackend.dto.response.AcademyModuleResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AcademyTenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Academy Phase 7 — CENTER/COMPLEX tự soạn khoá đào tạo NỘI BỘ cho nhân sự của
 * chính mình. Gate 2 lớp: role ở đây (CENTER/COMPLEX), quyền sở hữu + gói cước ở
 * {@code AcademyTenantServiceImpl}.
 *
 * <p>Khoá tạo qua đây LUÔN mang {@code partnerId} = root tenant của caller —
 * không bao giờ lộ lên catalog global ({@code /api/public/academy/**} chỉ đọc
 * {@code partnerId IS NULL}).</p>
 */
@RestController
@RequestMapping("/api/academy/tenant")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER','COMPLEX')")
@Tag(name = "Academy Tenant", description = "Soạn khoá Academy nội bộ — [WEB] CENTER/COMPLEX")
public class AcademyTenantController {

    private final AcademyTenantService academyTenantService;

    @GetMapping("/courses")
    public ResponseEntity<List<AcademyCourseResponse>> listCourses(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyTenantService.listCourses(user.getId()));
    }

    @GetMapping("/courses/{id}")
    public ResponseEntity<AcademyCourseResponse> getCourse(
            @PathVariable Integer id, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(academyTenantService.getCourse(user.getId(), id));
    }

    @Operation(summary = "Tạo khoá — chặn nếu gói không có tính năng Academy nội bộ")
    @PostMapping("/courses")
    public ResponseEntity<AcademyCourseResponse> createCourse(
            @AuthenticationPrincipal User user, @Valid @RequestBody AcademyTenantCourseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyTenantService.createCourse(user.getId(), request));
    }

    @PutMapping("/courses/{id}")
    public ResponseEntity<AcademyCourseResponse> updateCourse(
            @PathVariable Integer id, @AuthenticationPrincipal User user,
            @Valid @RequestBody AcademyTenantCourseRequest request) {
        return ResponseEntity.ok(academyTenantService.updateCourse(user.getId(), id, request));
    }

    @PatchMapping("/courses/{id}/publish")
    public ResponseEntity<AcademyCourseResponse> setPublished(
            @PathVariable Integer id, @AuthenticationPrincipal User user, @RequestParam boolean published) {
        return ResponseEntity.ok(academyTenantService.setPublished(user.getId(), id, published));
    }

    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourse(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        academyTenantService.deleteCourse(user.getId(), id);
    }

    @PostMapping("/modules")
    public ResponseEntity<AcademyModuleResponse> createModule(
            @AuthenticationPrincipal User user, @Valid @RequestBody AcademyModuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyTenantService.createModule(user.getId(), request));
    }

    @PutMapping("/modules/{id}")
    public ResponseEntity<AcademyModuleResponse> updateModule(
            @PathVariable Integer id, @AuthenticationPrincipal User user,
            @Valid @RequestBody AcademyModuleRequest request) {
        return ResponseEntity.ok(academyTenantService.updateModule(user.getId(), id, request));
    }

    @DeleteMapping("/modules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteModule(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        academyTenantService.deleteModule(user.getId(), id);
    }

    @PatchMapping("/modules/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderModules(@AuthenticationPrincipal User user, @RequestBody AcademyReorderRequest request) {
        academyTenantService.reorderModules(user.getId(), request);
    }

    @PostMapping("/lessons")
    public ResponseEntity<AcademyLessonResponse> createLesson(
            @AuthenticationPrincipal User user, @Valid @RequestBody AcademyLessonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(academyTenantService.createLesson(user.getId(), request));
    }

    @PutMapping("/lessons/{id}")
    public ResponseEntity<AcademyLessonResponse> updateLesson(
            @PathVariable Integer id, @AuthenticationPrincipal User user,
            @Valid @RequestBody AcademyLessonRequest request) {
        return ResponseEntity.ok(academyTenantService.updateLesson(user.getId(), id, request));
    }

    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLesson(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        academyTenantService.deleteLesson(user.getId(), id);
    }

    @PatchMapping("/lessons/reorder")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderLessons(@AuthenticationPrincipal User user, @RequestBody AcademyReorderRequest request) {
        academyTenantService.reorderLessons(user.getId(), request);
    }

    @PostMapping(value = "/lessons/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AcademyLessonResponse> uploadLessonFile(
            @PathVariable Integer id, @AuthenticationPrincipal User user,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(academyTenantService.uploadLessonFile(user.getId(), id, file));
    }
}
