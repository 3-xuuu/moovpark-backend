package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request DTOs cho Report & ReportTemplate modules.
 */
public class ReportRequests {

    // ==================== REPORT TEMPLATES ====================

    public record CreateReportTemplateRequest(
            @NotBlank(message = "Title is required")
            String title,
            String description,
            Integer courseId
    ) {}

    public record UpdateReportTemplateRequest(
            @NotBlank(message = "Title is required")
            String title,
            String description
    ) {}

    // ==================== REPORTS ====================

    public record CreateReportRequest(
            @NotNull(message = "Student ID is required")
            Integer studentId,
            @NotNull(message = "Class ID is required")
            Integer classId,
            Integer programId,
            Integer teacherId,
            String comment,
            List<ReportDetailInfo> results
    ) {}

    public record UpdateReportRequest(
            String comment,
            List<ReportDetailInfo> results
    ) {}
}
