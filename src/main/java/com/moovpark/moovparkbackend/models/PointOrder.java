package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Đơn tiêu điểm: một lần trừ điểm tại một quầy, một người bán (V24, docs/WALLET_POINTS_PLAN.md §3.1,
 * §4.2). Một đơn chỉ dùng một loại điểm. Đơn PAID có giá trị đối soát; đơn REWARD là đổi quà, giá trị tiền bằng 0.
 */
@Entity
@Table(name = "point_orders")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointOrder extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    /** Tổ hợp hoặc một khu (luật 10). */
    @Column(name = "seller_node_id", nullable = false)
    private Integer sellerNodeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private PointOrderStatus status;

    @Column(name = "total_points", nullable = false)
    private int totalPoints;

    @Column(name = "paid_points", nullable = false)
    private int paidPoints;

    @Column(name = "bonus_points", nullable = false)
    private int bonusPoints;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "point_type", nullable = false, length = 10)
    private PointType pointType = PointType.PAID;

    @Column(name = "receipt_no", length = 20)
    private String receiptNo;

    @Column(name = "money_value", nullable = false, precision = 18, scale = 2)
    private BigDecimal moneyValue;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "staff_user_id", nullable = false)
    private Integer staffUserId;

    @Column(name = "pay_token_id")
    private Integer payTokenId;

    /** W6 (V29): đơn trừ bằng thẻ MoovPass của con — {@code payTokenId} null. */
    @Column(name = "moov_pass_key_id")
    private Integer moovPassKeyId;

    /** W6 (V29): đơn trả yêu cầu nạp buổi MoovPass — không huỷ ở quầy được (buổi đã cộng vào thẻ). */
    @Column(name = "moov_pass_topup_request_id")
    private Integer moovPassTopUpRequestId;

    @Column(name = "request_key", nullable = false, length = 64)
    private String requestKey;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "voided_by_user_id")
    private Integer voidedByUserId;

    @Column(name = "void_reason", length = 500)
    private String voidReason;

    @Builder.Default
    @Column(name = "einvoice_status", nullable = false, length = 20)
    private String einvoiceStatus = "NONE";
}
