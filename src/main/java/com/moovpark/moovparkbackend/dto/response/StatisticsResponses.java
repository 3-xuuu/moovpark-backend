package com.moovpark.moovparkbackend.dto.response;

import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho Statistics module.
 * WHY: .NET PartnerController has 2 heavy aggregation endpoints:
 * StudentRegistrationStats and TeacherMonthlyStatistics.
 */
public class StatisticsResponses {

    /**
     * WHY: .NET aggregates registrations + attendance + leave requests + invoices per student.
     * Used for the "Student Registration Statistics" view.
     */
    public record StudentRegistrationStats(
            Integer studentId,
            String studentName,
            String parentName,
            String className,
            long totalRegistrations,
            long totalPresent,
            long totalAbsent,
            long totalLate,
            long totalLeaveRequests,
            long totalInvoices
    ) {}

    /**
     * WHY: .NET calculates teacher attendance rate = check-ins / scheduled sessions.
     * Used for the "Teacher Monthly Statistics" view.
     */
    public record TeacherMonthlyStats(
            Integer teacherId,
            String teacherName,
            long scheduledSessions,
            long checkedInSessions,
            double attendanceRate
    ) {}

    /** Wrapper cho list response. */
    public record StudentStatsResult(
            List<StudentRegistrationStats> students,
            long totalStudents
    ) {}

    public record TeacherStatsResult(
            List<TeacherMonthlyStats> teachers,
            long totalTeachers
    ) {}

    // --- System Admin DTOs ---

    public record SystemOverviewStats(
            long totalCenters,
            long activeCenters,
            long totalPartners,
            long totalTeachers,
            long totalStudents,
            long totalStaff,
            long totalKeysGenerated,
            long systemRevenue
    ) {}
}
