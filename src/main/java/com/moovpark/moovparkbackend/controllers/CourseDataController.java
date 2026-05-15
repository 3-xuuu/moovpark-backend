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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/course-data")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
@Tag(name = "Course Data", description = "Premium: CoursesWithMoovPark catalog management")
public class CourseDataController {

    private final CourseDataService courseDataService;

    @Operation(summary = "List all course data for a partner")
    @GetMapping
    public ResponseEntity<List<CourseDataResponse>> list(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(courseDataService.getCourseDataList(partnerId));
    }

    @Operation(summary = "Get course data detail")
    @GetMapping("/{id}")
    public ResponseEntity<CourseDataResponse> detail(
            @PathVariable Integer id,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(courseDataService.getCourseData(id, partnerId));
    }

    @Operation(summary = "Create course data with optional marketing image and gallery")
    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<CourseDataResponse> create(
            @RequestPart("data") @Valid CreateCourseDataRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image,
            @RequestPart(value = "gallery", required = false) List<MultipartFile> gallery,
            @RequestParam Integer partnerId) {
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
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(courseDataService.updateCourseData(id, request, image, gallery, partnerId));
    }

    @Operation(summary = "Toggle course data active/inactive")
    @PatchMapping("/{id}/toggle-active")
    public ResponseEntity<CourseDataResponse> toggleActive(
            @PathVariable Integer id,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(courseDataService.toggleActive(id, partnerId));
    }

    @Operation(summary = "Delete course data and its marketing image")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id, @RequestParam Integer partnerId) {
        courseDataService.deleteCourseData(id, partnerId);
    }
}

