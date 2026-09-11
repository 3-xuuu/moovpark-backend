package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Đã chuyển tiền cho 1 người trong 1 kỳ — xem V20260911_08. */
@Entity
@Table(name = "payroll_payouts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollPayout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "period_id", nullable = false)
    private Integer periodId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", nullable = false, length = 10)
    private PayrollSubjectType subjectType;

    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 10)
    private String currency;

    @Column(length = 500)
    private String note;

    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    @Column(name = "paid_by")
    private Integer paidBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
