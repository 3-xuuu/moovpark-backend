package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * Request DTOs cho CourseData module (Premium: CoursesWithMoovPark).
 */
public class CourseDataRequests {

    public record CreateCourseDataRequest(
            @NotNull(message = "Course ID is required")
            Integer courseId,
            String introduction,
            Integer categoryId,
            Integer levelId,
            String imageUrl,
            List<String> gallery,
            Map<String, List<String>> extraFields
    ) {}

    public record UpdateCourseDataRequest(
            String introduction,
            Integer categoryId,
            Integer levelId,
            String imageUrl,
            List<String> gallery,
            Map<String, List<String>> extraFields
    ) {}
}
