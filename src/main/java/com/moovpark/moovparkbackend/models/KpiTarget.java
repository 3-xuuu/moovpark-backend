package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Chỉ tiêu KPI tháng cho 1 SALES (hoặc cả phòng khi staffId null). So với
 * actual roll-up từ leads để hiện target-vs-actual.
 */
@Entity
@Table(name = "kpi_targets")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KpiTarget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** SALES cụ thể; null = mục tiêu cả phòng. */
    @Column(name = "staff_id")
    private Integer staffId;

    /** Mốc tháng — luôn lưu ngày mùng 1. */
    @Column(nullable = false)
    private LocalDate period;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private KpiMetric metric;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal target;

    /** NULL = legacy target written before V122; readers use it only as fallback. */
    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
