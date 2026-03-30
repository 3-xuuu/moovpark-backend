package com.moovpark.moovparkbackend.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Admin and Dashboard Response DTOs.
 */
public class AdminResponses {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PartnerDashboardData {
        private List<Map<String, Object>> scannedTickets;
        private Long totalScans;
        private Long totalScannedUnique;
        private Long totalKeys;
        private Double usageRate;
        private List<Map<String, Object>> dailyData;
        private List<Map<String, Object>> staffList;
    }


    public record DashboardData(
            long totalStudents,
            long totalTeachers,
            long totalClasses,
            long totalPartners,
            List<MonthlyRevenue> revenueChart,
            List<RecentActivity> activities
    ) {}

    public record MonthlyRevenue(String month, Double amount) {}
    public record RecentActivity(String type, String description, String time) {}
}
