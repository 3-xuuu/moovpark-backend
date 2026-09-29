package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.models.enums.PayrollPayType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * PayrollItem — một dòng trong bảng lương (BASE/ALLOWANCE/COMMISSION/BONUS/
 * DEDUCTION/ADJUSTMENT). {@code amount} cho phép ÂM — mirror RevenueLedger.
 * Xem WHY đầy đủ ở V20260811_03__create_payroll.sql.
 */
@Entity
@Table(name = "payroll_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "period_id", nullable = false)
    private Integer periodId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Id của chủ thể nhận lương — trỏ tới {@code staffs} hay {@code teachers} tuỳ {@link #subjectType}. */
    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    /**
     * Chủ thể nhận lương. Mặc định STAFF để dòng cũ (toàn nhân sự) và mọi lời
     * gọi builder chưa khai báo đều giữ nguyên hành vi trước khi có giáo viên.
     */
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 10)
    private PayrollSubjectType subjectType = PayrollSubjectType.STAFF;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private PayrollItemType itemType;

    @Column(length = 200)
    private String label;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    private String currency;

    /** Nguồn phụ cấp cố định (compensation_allowances.id) — null = nhập tay/nguồn khác. */
    @Column(name = "allowance_id")
    private Integer allowanceId;

    /** Nguồn quy tắc khấu trừ (payroll_deduction_rules.id) — null = không phải dòng theo quy tắc. */
    @Column(name = "rule_id")
    private Integer ruleId;

    /** Nguồn tự động (P2). NULL = nhập tay. */
    @Column(name = "source_type", length = 40)
    private String sourceType;

    @Column(name = "source_ref_id")
    private Long sourceRefId;

    @Column(name = "rule_percent", precision = 5, scale = 2)
    private BigDecimal rulePercent;

    @Column(name = "base_amount", precision = 14, scale = 2)
    private BigDecimal baseAmount;

    /** Snapshot cách trả và số đơn vị công của BASE part-time tại thời điểm lập kỳ. */
    @Enumerated(EnumType.STRING)
    @Column(name = "pay_type", length = 20)
    private PayrollPayType payType;

    @Column(name = "work_units", precision = 10, scale = 2)
    private BigDecimal workUnits;

    @Column(length = 500)
    private String note;

    @Column(name = "created_by")
    private Integer createdBy;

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
