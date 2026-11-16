package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * PayrollPeriod — bảng lương của một tháng cho toàn cây tenant (root + chi
 * nhánh). Chỉ ROOT tạo/khoá/duyệt (enforce ở PayrollServiceImpl) — xem WHY ở
 * migration.
 */
@Entity
@Table(name = "payroll_periods")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Luôn lưu ngày mùng 1 (yyyy-MM-01). */
    @Column(nullable = false)
    private LocalDate period;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PayrollPeriodStatus status = PayrollPeriodStatus.DRAFT;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(name = "total_gross", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal totalGross = BigDecimal.ZERO;

    @Column(name = "total_deduction", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal totalDeduction = BigDecimal.ZERO;

    @Column(name = "total_net", nullable = false, precision = 14, scale = 2)
    @Builder.Default
    private BigDecimal totalNet = BigDecimal.ZERO;

    /** Người tạo kỳ (user id). Null = kỳ cũ, không rõ người tạo. */
    @Column(name = "created_by")
    private Integer createdBy;

    @Column(name = "staff_count", nullable = false)
    @Builder.Default
    private int staffCount = 0;

    @Column(length = 500)
    private String note;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;
    @Column(name = "locked_by")
    private Integer lockedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;
    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;
    @Column(name = "paid_by")
    private Integer paidBy;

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
