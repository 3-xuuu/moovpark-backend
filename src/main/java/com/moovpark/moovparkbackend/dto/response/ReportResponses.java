package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;

import java.time.LocalDate;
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

    // WHY tra ca sessionDate + createdAt: FE can phan biet "ngay buoi hoc"
    // (business) vs "ngay tao record" (audit). Legacy report co sessionDate=null
    // → FE fallback hien createdAt.
    public record ReportSummary(
            Integer id,
            String studentName,
            String teacherName,
            String className,
            String programName,
            String comment,
            String fileUrl,
            LocalDate sessionDate,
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
            LocalDate sessionDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
