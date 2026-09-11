package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Quy tắc khấu trừ % lương cứng do tenant tự đặt — xem V20260911_08. */
@Entity
@Table(name = "payroll_deduction_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PayrollDeductionRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percent;

    @Column(name = "cap_amount", precision = 14, scale = 2)
    private BigDecimal capAmount;

    /** STAFF | TEACHER | ALL — string thay enum để thêm nhóm mới không cần migration. */
    @Builder.Default
    @Column(name = "applies_to", nullable = false, length = 10)
    private String appliesTo = "ALL";

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "created_by")
    private Integer createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
