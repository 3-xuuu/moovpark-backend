package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PassConfigType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * CenterKeyConfig â€” Cáº¥u hÃ¬nh giÃ¡ MoovPass key cho tá»«ng Center.
 *
 * WHY tÃ¡ch báº£ng riÃªng thay vÃ¬ JSONB trong Partner.passConfigs:
 * â†’ Cáº§n version history (effectiveFrom/effectiveTo) Ä‘á»ƒ audit trail.
 * â†’ System Admin cáº§n query cross-center (JOIN, WHERE, ORDER BY).
 * â†’ JSONB khÃ´ng há»— trá»£ indexing/unique constraint trÃªn sub-fields.
 *
 * Design: "close old + create new" pattern (immutable pricing records).
 * Active config = effectiveTo IS NULL.
 * Constraint: Chá»‰ 1 active config per (centerId, passType).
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
     * WHY: LÆ°u int (1=Entry, 2=Day, 3=Session) â€” backward-compatible vá»›i .NET.
     * Java enum PassConfigType chá»‰ dÃ¹ng trong business logic, khÃ´ng persist trá»±c tiáº¿p.
     */
    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(precision = 18, scale = 2, nullable = false)
    private BigDecimal price;

    /**
     * WHY: Multi-currency support â€” project hÆ°á»›ng tá»›i 6 nÆ°á»›c.
     * Default SGD (Singapore), VND (Vietnam). Má»Ÿ rá»™ng: MYR, THB, IDR, PHP...
     */
    @Column(name = "currency_code", length = 3, nullable = false)
    @Builder.Default
    private String currencyCode = "SGD";

    // â”€â”€â”€â”€ Entry Pass fields â”€â”€â”€â”€
    @Column(name = "default_usage_count")
    private Integer defaultUsageCount;

    @Column(name = "price_per_entry", precision = 18, scale = 2)
    private BigDecimal pricePerEntry;

    // â”€â”€â”€â”€ Day Pass fields â”€â”€â”€â”€
    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "price_per_day", precision = 18, scale = 2)
    private BigDecimal pricePerDay;

    // â”€â”€â”€â”€ Session Pass fields â”€â”€â”€â”€
    @Column(name = "default_sessions")
    private Integer defaultSessions;

    @Column(name = "price_per_session", precision = 18, scale = 2)
    private BigDecimal pricePerSession;

    // â”€â”€â”€â”€ Versioning â”€â”€â”€â”€

    /**
     * WHY: effectiveFrom/To implement "close old + create new" pattern.
     * Active config: effectiveTo IS NULL.
     * Historical config: effectiveTo IS NOT NULL.
     */
    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    // â”€â”€â”€â”€ Relationships â”€â”€â”€â”€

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
    @Column(name = "marketing_features", columnDefinition = "TEXT")
    private String marketingFeatures;

    @Column(name = "marketing_name", columnDefinition = "VARCHAR(255)")
    private String marketingName;

    /**
     * I18n cache cho marketingFeatures â€” JSON {"vi":"...","en":"...",...}.
     * WHY: Marketing copy cua ticket can hien thi multilingual o landing tenant
     *      (FlagshipTickets). Pattern y het Partner.introductionI18n / Faq.questionI18n.
     */
    @Column(name = "marketing_features_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> marketingFeaturesI18n;

    /** I18n cache cho marketingName. */
    @Column(name = "marketing_name_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> marketingNameI18n;

    // â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€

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
