package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * MoovPassResponse DTOs.
 */
public class MoovPassResponses {

    /**
     * Lookup info de tra cuu thong tin be khi quet QR pass (KHONG consume).
     * <p>
     * <b>Use case nghiep vu:</b> Be vao cong da check-in roi nhung bi lac, staff
     * khong biet con ai -> quet QR pass cua be -> hien thi thong tin de lien lac
     * voi phu huynh. Endpoint nay TUYET DOI khong sua state cua pass
     * (firstScanAt, remainingSessions) va khong ghi scan log.
     * <p>
     * <b>Why tach khoi CheckInResult:</b>
     *   - CheckInResult la sucess/failure cua hanh dong consume, chua summary
     *     toi thieu cho gate workflow.
     *   - LookupResponse la profile day du cho viec lien lac (parentPhone) va
     *     trang thai pass de staff biet pass con valid khong.
     */
    public record MoovPassLookupResponse(
            boolean success,
            String message,
            // ── Pass info ──
            String keyCode,
            /** "active" | "used" | "expired" | "revoked" | "unused" — tinh tu MoovPassKey.computeStatus() */
            String passStatus,
            /** "Entry Pass" | "Day Pass" | "Session Pass" */
            String passTypeName,
            Integer totalSessions,
            Integer remainingSessions,
            LocalDateTime firstScanAt,
            LocalDateTime lastScanAt,
            // ── Student info ──
            Integer studentId,
            String studentName,
            String studentGender,
            String studentDateOfBirth,
            // ── Parent info ──
            Integer parentId,
            String parentName,
            String parentPhone,
            String parentEmail,
            // ── Class info (neu Session Pass) ──
            Integer classId,
            String className
    ) {}

    public record CheckInResult(
            boolean success,
            String message,
            String studentName,
            String className,
            Integer remainingSessions,
            String passCategory,   // MoovPass | ClassPass
            String passTypeName,   // display text: "Entry Pass (single-use)" | "Day Pass (24h unlimited)" | "Session Pass"
            // ── Raw fields cho staff-web result modal (badge loại vé + mã vé + remaining) ──
            Integer moovPassKeyId,
            String keyCode,
            Integer passType,       // numeric 1=Entry, 2=Day, 3=Session — dùng cho passTypeKey() FE
            Integer scansUsed,
            Integer maxScans,
            String partnerName,
            LocalDateTime scannedAt,
            LocalDateTime firstScanAt,
            LocalDateTime expirationAt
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
            Integer passType,
            /** TC-H-09: tên học viên của thẻ để tra lịch sử theo tên; null nếu thẻ chưa gắn học viên. */
            String studentName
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

    // ──────────────── [WEB ADMIN] Scan history rows ────────────────

    /**
     * 1 row của bảng MoovPass Scan History (admin) — enrich từ scan log + joined
     * relations (key, student, staff, partner) để FE không phải N+1 fetch.
     */
    public record ScanHistoryRow(
            Integer id,
            String keyCode,
            Integer passType,        // 1=Entry, 2=Day, 3=Session
            Integer passCategory,    // 1=MoovPass, 2=ClassPass
            String studentName,
            String className,
            Integer staffId,
            String staffName,
            Integer partnerId,
            String partnerName,
            LocalDateTime scannedAt
    ) {}
}
