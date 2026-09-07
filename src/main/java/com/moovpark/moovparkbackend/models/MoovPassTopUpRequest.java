package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * MoovPassTopUpRequest — phụ huynh XIN nạp thêm buổi vào thẻ Session Pass,
 * staff DUYỆT (chốt số buổi + giá, có thể giảm giá) mới mở đường trả tiền.
 * Xem migration V20260907_02 + docs/TUITION_PLAN.md Pha 3.
 *
 * <p>{@link #requestedSessions} là số phụ huynh xin — chỉ để hiển thị/tham
 * khảo. {@link #approvedSessions}/{@link #unitPrice}/{@link #baseAmount}/
 * {@link #totalAmount} đều NULL cho tới lúc staff duyệt: đó là thời điểm CHỐT
 * giá thật, mirror đúng cách {@code TuitionChargeServiceImpl
 * .generateForRegistration} snapshot giá lúc staff bấm, không phải lúc đơn
 * được tạo — giá có thể đã đổi giữa hai thời điểm.</p>
 */
@Entity
@Table(name = "moov_pass_topup_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassTopUpRequest extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "moov_pass_key_id", nullable = false)
    private Integer moovPassKeyId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "requested_sessions", nullable = false)
    private Integer requestedSessions;

    @Column(name = "approved_sessions")
    private Integer approvedSessions;

    @Column(name = "unit_price", precision = 18, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(name = "base_amount", precision = 18, scale = 2)
    private BigDecimal baseAmount;

    @Column(name = "discount_amount", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "discount_reason", length = 255)
    private String discountReason;

    @Column(name = "total_amount", precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private MoovPassTopUpRequestStatus status = MoovPassTopUpRequestStatus.PENDING;

    @Column(name = "reject_reason", length = 255)
    private String rejectReason;

    @Column(name = "requested_at", nullable = false)
    @Builder.Default
    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;
}
