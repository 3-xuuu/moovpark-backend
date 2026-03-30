package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.AcademicProgram;
import com.moovpark.moovparkbackend.models.Course;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.services.AcademicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * AcademicController - Quản lý Chương trình (Program), Khóa học (Course) và Bài học (Lesson).
 * Port từ AcademicController.cs (moovpark_api)
 */
@RestController
@RequestMapping("/api/academic")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Academic", description = "Academic Program and Course Management APIs")
public class AcademicController {

    private final AcademicService academicService;

    // --- PROGRAMS ---
    @Operation(summary = "Get all programs for a partner")
    @GetMapping("/programs")
    public ResponseEntity<?> getPrograms(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(academicService.getPrograms(partnerId));
    }

    @Operation(summary = "Get program details")
    @GetMapping("/programs/{id}")
    public ResponseEntity<?> getProgram(@PathVariable Integer id, @RequestParam Integer partnerId) {
        return ResponseEntity.ok(academicService.getProgram(id, partnerId));
    }

    @Operation(summary = "Create a new program")
    @PostMapping("/programs")
    public ResponseEntity<?> createProgram(@RequestBody AcademicProgram program, @RequestParam Integer partnerId) {
        AcademicProgram created = academicService.createProgram(program, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", created));
    }

    @Operation(summary = "Edit an existing program")
    @PutMapping("/programs/{id}")
    public ResponseEntity<?> editProgram(@PathVariable Integer id, @RequestBody AcademicProgram program, @RequestParam Integer partnerId) {
        program.setId(id);
        AcademicProgram updated = academicService.editProgram(program, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", updated));
    }

    @Operation(summary = "Delete a program")
    @DeleteMapping("/programs/{id}")
    public ResponseEntity<?> deleteProgram(@PathVariable Integer id, @RequestParam Integer partnerId) {
        academicService.deleteProgram(id, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Program deleted successfully"));
    }

    // --- COURSES ---
    @Operation(summary = "Get courses for a program")
    @GetMapping("/programs/{programId}/courses")
    public ResponseEntity<?> getCourses(@PathVariable Integer programId, @RequestParam Integer partnerId) {
        return ResponseEntity.ok(academicService.getCourses(programId, partnerId));
    }

    @Operation(summary = "Create course payload with activities")
    @PostMapping(value = "/courses", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> createCourse(
            @ModelAttribute Course course,
            @RequestParam(required = false) MultipartFile file,
            @RequestParam(required = false) String activitiesColumns,
            @RequestParam(required = false) String activitiesData,
            @RequestParam Integer partnerId) {
        
        String[] columns = activitiesColumns != null && !activitiesColumns.isBlank() ? activitiesColumns.split(",") : new String[0];
        Course created = academicService.createCourse(course, file, columns, activitiesData, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", created));
    }

    @Operation(summary = "Edit course payload with activities")
    @PutMapping(value = "/courses/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> editCourse(
            @PathVariable Integer id,
            @ModelAttribute Course course,
            @RequestParam(required = false) MultipartFile file,
            @RequestParam(required = false) String activitiesColumns,
            @RequestParam(required = false) String activitiesData,
            @RequestParam Integer partnerId) {
        
        course.setId(id);
        String[] columns = activitiesColumns != null && !activitiesColumns.isBlank() ? activitiesColumns.split(",") : new String[0];
        Course updated = academicService.editCourse(course, file, columns, activitiesData, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", updated));
    }

    @Operation(summary = "Delete an existing course")
    @DeleteMapping("/courses/{id}")
    public ResponseEntity<?> deleteCourse(@PathVariable Integer id, @RequestParam Integer partnerId) {
        academicService.deleteCourse(id, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Course deleted successfully"));
    }

    // --- LESSONS ---
    @Operation(summary = "Get lessons for a course")
    @GetMapping("/courses/{courseId}/lessons")
    public ResponseEntity<?> getLessons(@PathVariable Integer courseId, @RequestParam Integer partnerId) {
        return ResponseEntity.ok(academicService.getLessons(courseId, partnerId));
    }

    @Operation(summary = "Create a lesson")
    @PostMapping("/courses/{courseId}/lessons")
    public ResponseEntity<?> createLesson(@PathVariable Integer courseId, @RequestBody Lesson lesson, @RequestParam Integer partnerId) {
        lesson.setCourseId(courseId);
        Lesson created = academicService.createLesson(lesson, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", created));
    }

    @Operation(summary = "Edit a lesson")
    @PutMapping("/lessons/{id}")
    public ResponseEntity<?> editLesson(@PathVariable Integer id, @RequestBody Lesson lesson, @RequestParam Integer partnerId) {
        lesson.setId(id);
        Lesson updated = academicService.editLesson(lesson, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "data", updated));
    }

    @Operation(summary = "Delete a lesson")
    @DeleteMapping("/lessons/{id}")
    public ResponseEntity<?> deleteLesson(@PathVariable Integer id, @RequestParam Integer partnerId) {
        academicService.deleteLesson(id, partnerId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Lesson deleted successfully"));
    }
}
