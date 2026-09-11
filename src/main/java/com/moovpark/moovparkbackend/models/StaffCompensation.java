package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollPayType;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Hợp đồng lương cứng của một Staff, có phiên bản theo thời gian.
 *
 * <p>WHY versioned thay vì 1 cột lương trên Staff: xem
 * V20260811_03__create_payroll.sql. Tăng lương = đóng dòng cũ
 * ({@code effectiveTo}) + insert dòng mới, KHÔNG update dòng cũ — bảng lương
 * các tháng trước vẫn snapshot đúng mức đã ký tại thời điểm đó.</p>
 */
@Entity
@Table(name = "staff_compensations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffCompensation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** Id chủ thể — {@code staffs} hay {@code teachers} tuỳ {@link #subjectType}. */
    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    /** Mặc định STAFF: dòng cũ trong DB đều là nhân sự (xem V20260908_01). */
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 10)
    private PayrollSubjectType subjectType = PayrollSubjectType.STAFF;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    /** NULL = hợp đồng đang áp dụng. */
    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "base_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal baseAmount;

    /** MONTHLY: baseAmount = lương tháng. PER_SESSION: baseAmount = đơn giá/buổi (GV). */
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "pay_type", nullable = false, length = 20)
    private PayrollPayType payType = PayrollPayType.MONTHLY;

    @Column(nullable = false, length = 10)
    private String currency;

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
