package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.CourseActivities;

import java.time.LocalDateTime;
import java.util.List;
import com.moovpark.moovparkbackend.services.storage.SignedFileUrl;

/**
 * Response DTOs cho Academic module.
 * WHY: Entity TUYỆT ĐỐI không được leak ra Controller — mọi response đều qua record này.
 */
public class AcademicResponses {

    // --- Program ---

    public record ProgramSummary(
            Integer id,
            Integer partnerId,
            String name,
            String description,
            String imageUrl,
            int courseCount,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            LocalDateTime createdAt
    ) {}

    public record ProgramDetail(
            Integer id,
            String name,
            String description,
            String imageUrl,
            List<CourseSummary> courses,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    // --- Course ---

    public record CourseSummary(
            Integer id,
            Integer partnerId,
            String title,
            String level,
            String fileUrl,
            Integer totalLessons,
            Integer programId,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            CourseInsightsMetadata insightsMetadata,
            LocalDateTime createdAt
    ) {}

    public record CourseDetail(
            Integer id,
            Integer partnerId,
            String title,
            String level,
            String fileUrl,
            Integer totalLessons,
            Integer programId,
            CourseActivities activities,
            List<LessonSummary> lessons,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            CourseInsightsMetadata insightsMetadata,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record CourseInsightsMetadata(
            Integer minAge,
            Integer maxAge,
            Integer levelOrder,
            List<Integer> prerequisiteCourseIds,
            List<Integer> nextCourseIds,
            List<String> targetSkills
    ) {}

    // --- Lesson ---

    public record LessonSummary(
            Integer id,
            String title,
            String content,
            String description,
            Integer courseId,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            LocalDateTime createdAt
    ) {}

    public record LessonDetail(
            Integer id,
            String title,
            String content,
            String description,
            Integer courseId,
            List<AttachmentResponse> attachments,
            /** FALSE = dang an khoi trang public. */
            boolean isVisible,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    // --- Attachment ---

    public record AttachmentResponse(
            Integer id,
            @SignedFileUrl String fileUrl,
            String fileType,
            String description
    ) {}
}
