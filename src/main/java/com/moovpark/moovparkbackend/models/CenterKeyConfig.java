package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CenterKeyConfig — Cấu hình giá MoovPass cho từng Center/Partner.
 */
@Entity
@Table(name = "center_key_configs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CenterKeyConfig extends BaseEntity {

    @Column(name = "center_id")
    private Integer centerId;

    @Column(name = "partner_id")
    private Integer partnerId;

    /** 1 = Entry, 2 = Day, 3 = Session */
    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(precision = 18, scale = 2, nullable = false)
    private BigDecimal price;

    @Column(name = "currency_code", length = 10)
    @Builder.Default
    private String currencyCode = "SGD";

    // Entry Pass
    @Column(name = "default_usage_count")
    private Integer defaultUsageCount;

    @Column(name = "price_per_entry", precision = 18, scale = 2)
    private BigDecimal pricePerEntry;

    // Day Pass
    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "price_per_day", precision = 18, scale = 2)
    private BigDecimal pricePerDay;

    // Session Pass
    @Column(name = "default_sessions")
    private Integer defaultSessions;

    @Column(name = "price_per_session", precision = 18, scale = 2)
    private BigDecimal pricePerSession;

    // Validity
    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
