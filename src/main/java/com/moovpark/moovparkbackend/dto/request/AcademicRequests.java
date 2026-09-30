package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

    /**
     * Nhan ban 1 chuong trinh KEM toan bo khoa hoc + bai hoc ben duoi.
     *
     * WHY bat buoc dat ten moi (khong tu them hau to "copy")?
     *   -> Ten chuong trinh la KHOA noi sheet khi import Excel (xem AcademicImportService).
     *      Sinh tu dong "X (copy)" se de lai ten rac ma user hiem khi doi lai, lam nguoi
     *      nhap lieu sau nay khong biet go ten nao. Bat dat ten ngay tai cho re hon nhieu.
     */
    public record CloneProgramRequest(
            @NotBlank(message = "New program name is required")
            String name
    ) {}

    // --- Course ---

    /**
     * Nhan ban 1 khoa hoc KEM toan bo bai hoc.
     *
     * @param targetProgramId chuong trinh dich; null = nhan ban tai cho (cung chuong trinh goc).
     */
    public record CloneCourseRequest(
            @NotBlank(message = "New course title is required")
            String title,
            Integer targetProgramId
    ) {}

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

    /** Full replacement của metadata dùng cho rule-based course recommendation. */
    public record UpdateCourseInsightsMetadataRequest(
            @Min(0) @Max(100) Integer minAge,
            @Min(0) @Max(100) Integer maxAge,
            @Min(0) Integer levelOrder,
            List<Integer> prerequisiteCourseIds,
            List<Integer> nextCourseIds,
            List<String> targetSkills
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
