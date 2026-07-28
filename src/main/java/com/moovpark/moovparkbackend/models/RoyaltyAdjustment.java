package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 1 bút toán điều chỉnh thủ công khi đối soát royalty — bù đắp doanh thu
 * ngoài revenue_ledger (học phí thu tay, dịch vụ ngoài luồng đăng ký...).
 * Chỉ thêm được khi {@link RoyaltyPeriod#getStatus()} còn DRAFT.
 */
@Entity
@Table(name = "royalty_adjustments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoyaltyAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    /** Có thể âm — giảm doanh thu đối soát (vd huỷ đơn phát hiện sau). */
    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
