package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.StatisticsResponses;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.StudentStatsResult;
import com.moovpark.moovparkbackend.dto.response.StatisticsResponses.TeacherStatsResult;

import java.time.LocalDate;

public interface StatisticsService {

        StudentStatsResult getStudentRegistrationStats(Integer partnerId);

        TeacherStatsResult getTeacherMonthlyStats(Integer partnerId, LocalDate fromDate, LocalDate toDate);

        // ──── Partner Admin ────
        StatisticsResponses.PartnerDashboardData getPartnerDashboardKpi(Integer partnerId);

        StatisticsResponses.StudentDistributionStats getStudentDistribution(Integer partnerId);

        // ──── System Admin ────
        StatisticsResponses.SystemOverviewStats getSystemOverviewStats();

        /**
         * WHY: Dashboard v2 — trả DTO nặng hơn bao gồm chart data (daily trend,
         * category, top centers).
         * Tất cả filter theo date range để client có thể drill-down.
         */
        StatisticsResponses.AdminDashboardResponse getAdminDashboard(
                        LocalDate fromDate, LocalDate toDate);

        // ──── Center Admin ────
        StatisticsResponses.CenterDashboardResponse getCenterDashboard(
                        Integer centerId, LocalDate fromDate, LocalDate toDate);

        StatisticsResponses.CenterRevenueReport getCenterRevenueReport(
                        Integer centerId, LocalDate fromDate, LocalDate toDate);
}
