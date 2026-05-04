package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho Statistics module.
 * WHY: .NET PartnerController has 2 heavy aggregation endpoints:
 * StudentRegistrationStats and TeacherMonthlyStatistics.
 */
public class StatisticsResponses {

        public record PartnerDashboardData(
                        Integer partnerId,
                        long totalKeysGenerated,
                        long totalScanLogsThisMonth,
                        double activeMoovPassRate,
                        long pendingRegistrations,
                        long activeStudents,
                        long activeTeachers) {
        }

        public record StudentDistributionStats(
                        long totalStudents,
                        long studyingStudents,
                        long reservedStudents,
                        long leavedStudents,
                        long graduatedStudents,
                        long totalLeaveRequests) {
        }

        /**
         * WHY: .NET aggregates registrations + attendance + leave requests + invoices
         * per student.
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
                        long totalInvoices) {
        }

        /**
         * WHY: .NET calculates teacher attendance rate = check-ins / scheduled
         * sessions.
         * Used for the "Teacher Monthly Statistics" view.
         */
        public record TeacherMonthlyStats(
                        Integer teacherId,
                        String teacherName,
                        long scheduledSessions,
                        long checkedInSessions,
                        double attendanceRate) {
        }

        /** Wrapper cho list response. */
        public record StudentStatsResult(
                        List<StudentRegistrationStats> students,
                        long totalStudents) {
        }

        public record TeacherStatsResult(
                        List<TeacherMonthlyStats> teachers,
                        long totalTeachers) {
        }

        // --- System Admin DTOs ---

        public record SystemOverviewStats(
                        long totalCenters,
                        long activeCenters,
                        long totalPartners,
                        long totalTeachers,
                        long totalStudents,
                        long totalStaff,
                        long totalKeysGenerated,
                        BigDecimal systemRevenue) {
        }

        // ──── Enhanced Dashboard (v2) ────

        /**
         * WHY: Dashboard v2 trả về structured data cho biểu đồ client-side.
         * Tất cả metrics đều filtered theo date range (fromDate-toDate).
         */
        public record AdminDashboardResponse(
                        SystemOverviewStats summary,
                        List<DailyKeyStats> dailyTrend,
                        List<CategoryStats> categoryBreakdown,
                        List<TopCenterStats> topCenters,
                        long keysInRange,
                        BigDecimal revenueInRange,
                        String currencyCode) {
        }

        /** WHY: Mỗi điểm trên area chart = 1 ngày, count keys generated ngày đó. */
        public record DailyKeyStats(
                        String date,
                        long keysGenerated,
                        BigDecimal revenue) {
        }

        /** WHY: Donut chart segments — split theo passCategory (Entry/Class). */
        public record CategoryStats(
                        String category,
                        long count) {
        }

        /** WHY: Horizontal bar chart — top N centers xếp hạng theo keys generated. */
        public record TopCenterStats(
                        Integer centerId,
                        String centerName,
                        long keysGenerated,
                        BigDecimal revenue) {
        }

        // ──── Center Admin DTOs ────
        public record CenterDashboardResponse(
                        long totalPartners,
                        long activePartners,
                        long totalTeachers,
                        long totalStudents,
                        BigDecimal totalRevenue,
                        List<TopPartnerStats> topPartners,
                        String currencyCode) {
        }

        public record TopPartnerStats(
                        Integer partnerId,
                        String partnerName,
                        BigDecimal revenue) {
        }

        public record CenterRevenueReport(
                        BigDecimal totalRevenue,
                        long totalKeys,
                        List<DailyKeyStats> dailyTrend,
                        List<PartnerRevenueItem> partnerBreakdown,
                        String currencyCode) {
        }

        public record PartnerRevenueItem(
                        Integer partnerId,
                        String partnerName,
                        long keysGenerated,
                        BigDecimal revenue,
                        double contributionPercentage) {
        }
}
