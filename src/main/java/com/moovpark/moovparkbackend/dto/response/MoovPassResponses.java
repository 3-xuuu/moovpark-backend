package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * MoovPassResponse DTOs.
 */
public class MoovPassResponses {

    public record CheckInResult(
            boolean success,
            String message,
            String studentName,
            String className,
            Integer remainingSessions,
            String passCategory, // MoovPass | ClassPass
            String passType      // Daily | Monthly (if Daily then show sessions)
    ) {}

    public record ClassDto(
            Integer id,
            String className,
            Integer partnerId
    ) {}

    public record ScanLogDetailDto(
            Integer moovPassKeyId,
            LocalDateTime scannedAt,
            Integer partnerMoovPassId,
            Integer staffId,
            String partnerName,
            String keyCode,
            Integer passType
    ) {}

    public record TodayHistoryResponse(
            long todayCount,
            long totalCount,
            List<ScanLogDetailDto> logs
    ) {}

    // ──────────────── [APP MoovPass] Scan Dashboard ────────────────

    /**
     * WHY: App MoovPass (Flutter, role = Staff / Gate Scanner) hiển thị 1 màn dashboard
     * gồm: list ticket gần nhất, tổng quét, tổng phát hành, tỉ lệ sử dụng, biểu đồ
     * theo ngày và danh sách staff. Tách record riêng để KHÔNG dùng chung với
     * PartnerDashboardData (admin web KPI) — tránh phá Single Responsibility.
     */
    public record ScanDashboardResponse(
            List<ScannedTicketDto> scannedTickets,
            long totalScanned,
            long totalTickets,
            double usageRate,
            List<DailyCountDto> dailyData,
            List<StaffSummaryDto> staffList
    ) {}

    public record ScannedTicketDto(
            String code,
            String userName,
            String staffName,
            String usedAt  // ISO-8601 string — mobile sẽ parse riêng
    ) {}

    public record DailyCountDto(
            String date,   // yyyy-MM-dd
            long count
    ) {}

    public record StaffSummaryDto(
            Integer id,
            String fullName,
            Integer partnerId
    ) {}
}
