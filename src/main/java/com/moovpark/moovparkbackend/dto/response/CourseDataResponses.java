package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho CourseData module (Premium: CoursesWithMoovPark).
 */
public class CourseDataResponses {

    public record CourseDataResponse(
            Integer id,
            String introduction,
            Integer courseId,
            String courseTitle,
            Integer categoryId,
            Integer levelId,
            String imageUrl,
            List<String> gallery,
            boolean active,
            Map<String, List<String>> extraFields,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
