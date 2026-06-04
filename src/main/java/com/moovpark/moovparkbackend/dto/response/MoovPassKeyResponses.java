package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Partner-side MoovPass Key management. */
public class MoovPassKeyResponses {

    /** Danh sách key — ManagerKey view. */
    public record KeySummary(
            Integer id,
            Integer parentId,
            Integer studentId,
            Integer centerId,
            Integer classId,
            Integer partnerMoovPassId,
            Integer partnerId,
            String keyCode,
            LocalDateTime generatedAt,
            LocalDateTime firstScanAt,
            String status,
            String lastStaffName,
            int passCategory,
            int passType,
            int totalSessions,
            int remainingSessions,
            String studentName,
            String parentName,
            String className
    ) {}

    /**
     * KPI counts cho card thong ke MoovPass — tinh tren TOAN scope (khong phan trang).
     * WHY tach khoi list paginated: list chi tra 1 page; card can tong toan bo.
     * status counts (unused/used/expired) mirror MoovPassKey.computeStatus().
     */
    public record KeyStats(
            long total,
            long unused,
            long used,
            long expired,
            long entry,
            long dayPass,
            long sessionPass
    ) {}

    /**
     * Form data cho GenerateKey GET — dropdowns.
     * availablePassTypes: pass types đã được SystemAdmin cấu hình giá cho center này.
     * Empty list = chưa có config → FE hiển thị warning, disable form.
     */
    public record GenerateFormData(
            List<UserSelection> users,
            List<ClassSelection> classes,
            List<Integer> availablePassTypes,
            List<PassTypeConfig> configs
    ) {}

    public record PassTypeConfig(int passType, Integer defaultQuantity, Integer defaultDuration) {}

    public record UserSelection(String id, String name) {}

    public record ClassSelection(Integer id, String className) {}

    /** Kết quả sau khi generate keys. */
    public record GenerateResult(
            int count,
            List<CreatedKey> keys
    ) {}

    public record CreatedKey(Integer id, String keyCode) {}

    /** Print view — chi tiết key kèm QR code. */
    public record PrintKeyData(
            Integer id,
            String keyCode,
            String qrCodeData,
            LocalDateTime generatedAt,
            int passCategory,
            int passType,
            int totalSessions,
            int remainingSessions,
            int durationDays,
            String studentName,
            String parentName,
            String className,
            String partnerName
    ) {}
}
