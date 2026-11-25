package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 kỳ đối soát royalty (partner + tháng). Xem migration V20260728_03 cho lý
 * do chọn 3 trạng thái DRAFT/CLOSED/COLLECTED.
 */
@Entity
@Table(name = "royalty_periods")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoyaltyPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /** 'YYYY-MM'. */
    @Column(name = "period", nullable = false, length = 7)
    private String period;

    @Column(name = "gross_snapshot", nullable = false)
    @Builder.Default
    private Long grossSnapshot = 0L;

    @Column(name = "adjustment_total", nullable = false)
    @Builder.Default
    private Long adjustmentTotal = 0L;

    /** TC-M-24: negative refund/credit lines (ledger ENROLLMENT_REFUND) of this month; already included in {@code grossSnapshot}. */
    @Column(name = "refund_credit_total", nullable = false)
    @Builder.Default
    private Long refundCreditTotal = 0L;

    @Column(name = "fee_rate_snapshot", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal feeRateSnapshot = BigDecimal.ZERO;

    @Column(name = "fee_amount", nullable = false)
    @Builder.Default
    private Long feeAmount = 0L;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "VND";

    /** True when the last recompute saw unproven/mixed currency evidence; keep it visible after close. */
    @Column(name = "review_required", nullable = false)
    @Builder.Default
    private boolean reviewRequired = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private RoyaltyPeriodStatus status = RoyaltyPeriodStatus.DRAFT;

    @Column(name = "closed_by_user_id")
    private Integer closedByUserId;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    /** Set when an admin reopens a CLOSED period; kept (not cleared on re-close) as the last-reopen trail. */
    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopen_reason", length = 500)
    private String reopenReason;

    @Column(name = "reopened_by_user_id")
    private Integer reopenedByUserId;

    @Column(name = "collected_at")
    private LocalDateTime collectedAt;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
