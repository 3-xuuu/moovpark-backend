package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Report & ReportTemplate modules.
 */
public class ReportResponses {

    // ==================== REPORT TEMPLATES ====================

    public record ReportTemplateResponse(
            Integer id,
            String title,
            String description,
            Integer courseId,
            String courseName,
            LocalDateTime createdAt
    ) {}

    // ==================== REPORTS ====================

    public record ReportSummary(
            Integer id,
            String studentName,
            String teacherName,
            String className,
            String programName,
            String comment,
            String fileUrl,
            LocalDateTime createdAt
    ) {}

    public record ReportDetail(
            Integer id,
            Integer classId,
            String className,
            Integer programId,
            String programName,
            Integer studentId,
            String studentName,
            Integer teacherId,
            String teacherName,
            String comment,
            String fileUrl,
            List<ReportDetailInfo> results,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
