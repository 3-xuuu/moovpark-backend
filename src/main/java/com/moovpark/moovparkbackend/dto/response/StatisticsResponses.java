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

        /**
         * KPI dashboard cho Partner (zone cua Complex hoac partner cua Center).
         *
         * WHY bo MoovPass-related fields (totalKeysGenerated, totalScanLogsThisMonth,
         * activeMoovPassRate)?
         *   → Partner KHONG tao MoovPass — chi Root (CENTER/COMPLEX) moi co quyen
         *     generate keys. Cac chi so MoovPass tai partner-level luon = 0 → vo nghia,
         *     misleading user. Thay bang metric thuc su cua partner: monthlyRevenue,
         *     confirmedInvoicesThisMonth.
         */
        public record PartnerDashboardData(
                        Integer partnerId,
                        long pendingRegistrations,
                        long activeStudents,
                        long activeTeachers,
                        BigDecimal monthlyRevenue,
                        long confirmedInvoicesThisMonth,
                        String currencyCode) {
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
                        double attendanceRate,
                        /**
                         * Số phút check-in muộn trung bình so với giờ bắt đầu buổi học.
                         *
                         * <p>WHY thêm (2026-07-30): trước đó chỉ biết giáo viên CÓ check-in hay
                         * không. Một người luôn check-in muộn 25 phút và một người luôn đúng giờ
                         * có cùng {@code attendanceRate} = 100%. An toàn để thêm field vì endpoint
                         * {@code /api/statistics/teachers} hiện chưa có client nào gọi.</p>
                         */
                        double avgMinutesLate) {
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

        /**
         * WHY them totalComplexes/activeComplexes:
         *   - Domain 3-tier: SYSTEM_ADMIN -> COMPLEX -> CENTER -> PARTNER.
         *   - Truoc V20260519: DTO chi co totalCenters/totalPartners -> tier Complex
         *     bi an khoi system dashboard => admin khong nhin thay so luong Complex
         *     dang van hanh tren platform.
         *
         * WHY doi systemRevenue: BigDecimal -> List&lt;RevenueBucket&gt;:
         *   - Platform da chay multi-currency (VND, SGD, ...). Gop 200,000 VND + 3 SGD
         *     = 200,003 la sai ca ke toan lan UX.
         *   - Bucket theo currency = 1 hang trong list, FE render 2 con so song song.
         */
        public record SystemOverviewStats(
                        long totalComplexes,
                        long activeComplexes,
                        long totalCenters,
                        long activeCenters,
                        long totalPartners,
                        long totalTeachers,
                        long totalStudents,
                        long totalStaff,
                        long totalKeysGenerated,
                        List<RevenueBucket> systemRevenue) {
        }

        /**
         * Doanh thu phan theo currency.
         * WHY tach keyCount: cho phep FE render breakdown "X key ~ Y VND" / "Z key ~ W SGD"
         * khong can goi them endpoint.
         */
        public record RevenueBucket(
                        String currencyCode,
                        BigDecimal amount,
                        long keyCount) {
        }

        // ──── Enhanced Dashboard (v2) ────

        /**
         * WHY: Dashboard v2 trả về structured data cho biểu đồ client-side.
         * Tất cả metrics đều filtered theo date range (fromDate-toDate).
         */
        /**
         * WHY revenueInRange: List&lt;RevenueBucket&gt; thay cho BigDecimal + currencyCode hardcode:
         *   - Service truoc day return "SGD" cho moi response → sai khi he thong co VND Complex.
         *   - Multi-bucket cho phep FE hien thi VND vs SGD song song khong can quy doi.
         */
        public record AdminDashboardResponse(
                        SystemOverviewStats summary,
                        List<DailyKeyStats> dailyTrend,
                        List<CategoryStats> categoryBreakdown,
                        List<TopCenterStats> topCenters,
                        long keysInRange,
                        List<RevenueBucket> revenueInRange) {
        }

        /**
         * Moi diem area chart = (1 ngay, 1 currency).
         * WHY them currencyCode: trend revenue gom VND+SGD vao cung 1 serie la sai.
         *   FE group by currencyCode -> 1 area chart / currency hoac toggle filter.
         */
        public record DailyKeyStats(
                        String date,
                        long keysGenerated,
                        BigDecimal revenue,
                        String currencyCode) {
        }

        /** WHY: Donut chart segments — split theo passCategory (Entry/Class). */
        public record CategoryStats(
                        String category,
                        long count) {
        }

        /**
         * WHY them currencyCode: revenue cua moi Center thuoc 1 currency (theo Complex
         *   parent). Truoc day FE rank theo "revenue" so sanh 200000 (VND) voi 300 (SGD)
         *   -> VND center luon "thang" → ranking misleading. Co currencyCode, FE co the
         *   tach 2 leaderboard hoac hien thi co cur prefix.
         */
        public record TopCenterStats(
                        Integer centerId,
                        String centerName,
                        long keysGenerated,
                        BigDecimal revenue,
                        String currencyCode) {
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

        /**
         * WHY them scope + platformFee fields (V20260530):
         *   - Platform fee 5% CHI ap dung cho COMPLEX (MoovPark thu cua to hop).
         *     CENTER mua goi subscription → KHONG chiu phi nen tang → fee = 0.
         *     ZONE (PARTNER con cua Complex) giu 100% hoc phi → fee = 0; phi nen tang
         *     do Complex cha gach o cap tong, khong hien per-zone.
         *   - Truoc day FE hardcode 5% cho moi role → CENTER/ZONE bi tru oan. Day fee
         *     ve BE = single source of truth, FE chi render theo scope.
         *
         * scope: "COMPLEX" | "CENTER" | "ZONE" — loai cua caller (currentAdmin), KHONG
         *   phai cua currencyRoot, de FE biet co nen hien block phi nen tang hay khong.
         * platformFeeRate: 0.05 neu scope=COMPLEX, nguoc lai 0.
         * platformFee = totalRevenue * platformFeeRate.
         * netRevenue = totalRevenue - platformFee (phan Complex thuc giu lai).
         */
        public record CenterRevenueReport(
                        BigDecimal totalRevenue,
                        long totalKeys,
                        List<DailyKeyStats> dailyTrend,
                        List<PartnerRevenueItem> partnerBreakdown,
                        String currencyCode,
                        String scope,
                        BigDecimal platformFeeRate,
                        BigDecimal platformFee,
                        BigDecimal netRevenue) {
        }

        /**
         * WHY sourceType: Sau khi tach revenue source theo cap (Root = MoovPass, Zone =
         * Invoice), 1 row trong breakdown co the den tu 2 source khac nhau. FE can biet
         * de label dung ("12 keys" vs "12 invoices") va render icon khac.
         *
         * Giá trị: "MOOVPASS" (root) | "INVOICE" (zone). Default "INVOICE" cho zone safety.
         */
        public record PartnerRevenueItem(
                        Integer partnerId,
                        String partnerName,
                        long keysGenerated,
                        BigDecimal revenue,
                        double contributionPercentage,
                        String sourceType) {
        }
}
