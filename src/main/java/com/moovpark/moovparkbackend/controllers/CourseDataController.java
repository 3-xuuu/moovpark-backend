package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.CourseDataRequests.*;
import com.moovpark.moovparkbackend.dto.response.CourseDataResponses.*;
import com.moovpark.moovparkbackend.services.CourseDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;

import java.util.List;

@RestController
@RequestMapping("/api/course-data")
@RequiredArgsConstructor
// Phân quyền gom về SecurityConfig (Endpoints.STAFF_ROUTES).
@Tag(name = "Course Data", description = "Premium: CoursesWithMoovPark catalog management")
public class CourseDataController {

    private final CourseDataService courseDataService;
    private final CallerContextService callerContextService;
    private final CourseRepository courseRepository;

    @Operation(summary = "List all course data for a partner")
    @GetMapping
    public ResponseEntity<List<CourseDataResponse>> list(
            @RequestParam Integer partnerId, @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        return ResponseEntity.ok(courseDataService.getCourseDataList(partnerId));
    }

    @Operation(summary = "Get course data detail")
    @GetMapping("/{id}")
    public ResponseEntity<CourseDataResponse> detail(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        return ResponseEntity.ok(courseDataService.getCourseData(id, partnerId));
    }

    @Operation(summary = "Create course data with optional marketing image and gallery")
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<CourseDataResponse> create(
            @RequestPart("data") @Valid CreateCourseDataRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestPart(value = "gallery", required = false) List<MultipartFile> gallery,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        var course = courseRepository.findById(request.courseId())
                .orElseThrow(() -> new ResourceNotFoundException("Course not found: " + request.courseId()));
        assertPartnerInScope(user, course.getPartnerId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseDataService.createCourseData(request, image, gallery, partnerId));
    }

    @Operation(summary = "Update course data with optional image replacement and gallery")
    @PutMapping(value = "/{id}", consumes = "multipart/form-data")
    public ResponseEntity<CourseDataResponse> update(
            @PathVariable Integer id,
            @RequestPart("data") @Valid UpdateCourseDataRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestPart(value = "gallery", required = false) List<MultipartFile> gallery,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        return ResponseEntity.ok(courseDataService.updateCourseData(id, request, image, gallery, partnerId));
    }

    @Operation(summary = "Toggle course data active/inactive")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<CourseDataResponse> toggleActive(
            @PathVariable Integer id,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        return ResponseEntity.ok(courseDataService.toggleActive(id, partnerId));
    }

    @Operation(summary = "Delete course data and its marketing image")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, @RequestParam Integer partnerId,
                       @AuthenticationPrincipal User user) {
        assertPartnerInScope(user, partnerId);
        courseDataService.deleteCourseData(id, partnerId);
    }

    private void assertPartnerInScope(User user, Integer partnerId) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)) {
            throw new ForbiddenException("Course data is outside your tenant scope.");
        }
    }
}
