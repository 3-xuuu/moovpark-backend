package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Khung chiết khấu tối đa theo nước và/hoặc gói (Phase D).
 *
 * <p>{@code country = null} là toàn cầu, {@code planId = null} là mọi gói. Bảng rỗng nghĩa là chưa cấu hình: mọi mức
 * chiết khấu đều phải qua duyệt. Tra khung theo thứ tự cụ thể nhất trước: (nước, gói) → (nước, mọi gói) → (toàn cầu,
 * gói) → (toàn cầu, mọi gói). Báo giá nhiều gói lấy khung CHẶT NHẤT trong các gói để không lách qua dòng rẻ nhất.</p>
 */
@Entity
@Table(name = "crm_discount_policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmDiscountPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(length = 10)
    private String country;

    @Column(name = "plan_id")
    private Integer planId;

    @Column(name = "rep_max_pct", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal repMaxPct = BigDecimal.ZERO;

    @Column(name = "manager_max_pct", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal managerMaxPct = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
