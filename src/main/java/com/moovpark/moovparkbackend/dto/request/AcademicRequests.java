package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Request DTOs cho Academic module (Programs, Courses, Lessons).
 */
public class AcademicRequests {

    // --- Program ---

    public record CreateProgramRequest(
            @NotBlank(message = "Program name is required")
            String name,
            String description,
            String imageUrl
    ) {}

    public record UpdateProgramRequest(
            @NotBlank(message = "Program name is required")
            String name,
            String description,
            String imageUrl
    ) {}

    // --- Course ---

    public record CreateCourseRequest(
            @NotBlank(message = "Course title is required")
            String title,
            String level,
            Integer totalLessons,
            @NotNull(message = "Program ID is required")
            Integer programId,
            List<String> activityColumns,
            List<Map<String, String>> activityRows
    ) {}

    public record UpdateCourseRequest(
            @NotBlank(message = "Course title is required")
            String title,
            String level,
            Integer totalLessons,
            List<String> activityColumns,
            List<Map<String, String>> activityRows
    ) {}

    // --- Lesson ---

    public record CreateLessonRequest(
            @NotBlank(message = "Lesson title is required")
            String title,
            String content,
            String description
    ) {}

    public record UpdateLessonRequest(
            @NotBlank(message = "Lesson title is required")
            String title,
            String content,
            String description
    ) {}
}
