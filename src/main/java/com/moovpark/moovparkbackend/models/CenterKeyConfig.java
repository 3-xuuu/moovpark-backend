package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PassConfigType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * CenterKeyConfig — Cấu hình giá MoovPass key cho từng Center.
 *
 * WHY tách bảng riêng thay vì JSONB trong Partner.passConfigs:
 * → Cần version history (effectiveFrom/effectiveTo) để audit trail.
 * → System Admin cần query cross-center (JOIN, WHERE, ORDER BY).
 * → JSONB không hỗ trợ indexing/unique constraint trên sub-fields.
 *
 * Design: "close old + create new" pattern (immutable pricing records).
 * Active config = effectiveTo IS NULL.
 * Constraint: Chỉ 1 active config per (centerId, passType).
 */
@Entity
@Table(name = "center_key_configs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CenterKeyConfig extends BaseEntity {

    @Column(name = "center_id", nullable = false)
    private Integer centerId;

    @Column(name = "partner_id")
    private Integer partnerId;

    /**
     * WHY: Lưu int (1=Entry, 2=Day, 3=Session) — backward-compatible với .NET.
     * Java enum PassConfigType chỉ dùng trong business logic, không persist trực tiếp.
     */
    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(precision = 18, scale = 2, nullable = false)
    private BigDecimal price;

    /**
     * WHY: Multi-currency support — project hướng tới 6 nước.
     * Default SGD (Singapore), VND (Vietnam). Mở rộng: MYR, THB, IDR, PHP...
     */
    @Column(name = "currency_code", length = 3, nullable = false)
    @Builder.Default
    private String currencyCode = "SGD";

    // ──── Entry Pass fields ────
    @Column(name = "default_usage_count")
    private Integer defaultUsageCount;

    @Column(name = "price_per_entry", precision = 18, scale = 2)
    private BigDecimal pricePerEntry;

    // ──── Day Pass fields ────
    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "price_per_day", precision = 18, scale = 2)
    private BigDecimal pricePerDay;

    // ──── Session Pass fields ────
    @Column(name = "default_sessions")
    private Integer defaultSessions;

    @Column(name = "price_per_session", precision = 18, scale = 2)
    private BigDecimal pricePerSession;

    // ──── Versioning ────

    /**
     * WHY: effectiveFrom/To implement "close old + create new" pattern.
     * Active config: effectiveTo IS NULL.
     * Historical config: effectiveTo IS NOT NULL.
     */
    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    // ──── Relationships ────

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "center_id", insertable = false, updatable = false)
    private Partner center;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    /**
     * WHY: Marketing content for the ticket (list of features/benefits).
     * Format: JSON string or newline-separated text.
     */
    @Column(name = "marketing_features", columnDefinition = "NVARCHAR(MAX)")
    private String marketingFeatures;

    @Column(name = "marketing_name", columnDefinition = "NVARCHAR(255)")
    private String marketingName;

    /**
     * I18n cache cho marketingFeatures — JSON {"vi":"...","en":"...",...}.
     * WHY: Marketing copy cua ticket can hien thi multilingual o landing tenant
     *      (FlagshipTickets). Pattern y het Partner.introductionI18n / Faq.questionI18n.
     */
    @Column(name = "marketing_features_i18n", columnDefinition = "NVARCHAR(MAX)")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> marketingFeaturesI18n;

    /** I18n cache cho marketingName. */
    @Column(name = "marketing_name_i18n", columnDefinition = "NVARCHAR(MAX)")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> marketingNameI18n;

    // ──── Domain Behavior ────

    @Transient
    public boolean isActive() {
        return effectiveTo == null;
    }

    @Transient
    public PassConfigType resolvePassConfigType() {
        return switch (passType) {
            case 1 -> PassConfigType.ENTRY;
            case 2 -> PassConfigType.DAY;
            case 3 -> PassConfigType.SESSION;
            default -> throw new IllegalStateException("Unknown passType: " + passType);
        };
    }

    @Transient
    public String getPassTypeName() {
        return switch (passType) {
            case 1 -> "Entry Pass";
            case 2 -> "Day Pass";
            case 3 -> "Session Pass";
            default -> "Unknown";
        };
    }
}
