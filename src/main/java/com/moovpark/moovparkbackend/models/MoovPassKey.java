package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Thẻ MoovPass (MoovPassKey).
 * 
 * WHY: Triệt tiêu Center & PartnerMoovPass — tất cả quy về Partner Aggregate Root.
 * Đồng bộ hóa computed properties.
 */
@Entity
@Table(name = "moov_pass_keys")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassKey extends BaseEntity {

    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "class_id")
    private Integer classId;

    /**
     * WHY: Liên kết key với GuestOrder gốc (nullable) để hỗ trợ resend email.
     * Member pass (student/parent) không có guestOrderId → null là hợp lệ.
     */
    @Column(name = "guest_order_id")
    private Integer guestOrderId;

    @Column(name = "key_code", nullable = false, length = 255)
    private String keyCode;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Column(name = "first_scan_at")
    private LocalDateTime firstScanAt;

    @Column(name = "duration_days", nullable = false)
    @Builder.Default
    private int durationDays = 30;

    @Column(name = "pass_category", nullable = false)
    private int passCategory;

    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(name = "qr_code_data", columnDefinition = "TEXT")
    private String qrCodeData;

    @Column(name = "qr_code_image_path", length = 255)
    private String qrCodeImagePath;

    @Column(name = "total_sessions")
    @Builder.Default
    private int totalSessions = 0;

    @Column(name = "remaining_sessions")
    @Builder.Default
    private int remainingSessions = 0;

    // --- Relationships (Lazy) ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @OneToMany(mappedBy = "moovPassKey", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MoovPassScanLog> scanLogs = new ArrayList<>();

    // ──────────────────── Domain Behavior ────────────────────

    @Transient
    public LocalDateTime getExpirationAtByTime() {
        if (firstScanAt == null) return null;

        // WHY: Business requirements: Entry = 4h (fixed) or custom, Day/Session = based on configured durationDays.
        return switch (passType) {
            case 1 -> firstScanAt.plusHours(4); 
            case 2 -> firstScanAt.plusDays(durationDays > 0 ? durationDays : 1);
            case 3 -> firstScanAt.plusDays(durationDays > 0 ? durationDays : 180);
            default -> firstScanAt.plusDays(durationDays > 0 ? durationDays : 30);
        };
    }

    @Transient
    public boolean isTimeExpired() {
        // WHY: Sử dụng UTC+7 sync với logic check-in.
        LocalDateTime now = LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7);

        // 1. Kiểm tra Hard Expiry (Shelf-life) kể từ ngày tạo (GeneratedAt).
        // Entry & Day Pass: 30 ngày. Session Pass: 180 ngày.
        long shelfLifeDays = (passType == 3) ? 180 : 30;
        if (java.time.temporal.ChronoUnit.DAYS.between(generatedAt, now) > shelfLifeDays) {
            return true;
        }

        // 2. Kiểm tra Expiry kể từ lúc quét lần đầu (Usage duration).
        LocalDateTime usageExpiry = getExpirationAtByTime();
        return usageExpiry != null && now.isAfter(usageExpiry);
    }

    @Transient
    public boolean isUsageExpired() {
        return remainingSessions <= 0;
    }

    /**
     * WHY: .NET dùng computed property phức tạp để tính status.
     * Gom lại trong 1 method duy nhất — enum-safe.
     */
    @Transient
    public String computeStatus() {
        if (isTimeExpired()) return "expired";
        if (isUsageExpired()) return "expired";
        if (scanLogs != null && !scanLogs.isEmpty()) return "used";
        return "unused";
    }

    /** WHY: Tên staff quét cuối cùng — dùng cho dashboard hiển thị. */
    @Transient
    public String getLastScannedStaffName() {
        if (scanLogs == null || scanLogs.isEmpty()) return null;
        return scanLogs.stream()
                .max(java.util.Comparator.comparing(MoovPassScanLog::getCreatedAt))
                .map(sl -> sl.getStaff() != null ? sl.getStaff().getFullName() : null)
                .orElse(null);
    }
}
