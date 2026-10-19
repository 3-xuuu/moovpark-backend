package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Một lần nạp điểm (V23, docs/WALLET_POINTS_PLAN.md §4.1). Số tiền và số điểm chụp lại lúc tạo —
 * khách nhận đúng thứ đã thấy khi bấm nạp, dù tổ hợp sửa gói sau đó.
 *
 * <p>Hoá đơn trỏ về đây qua {@code invoices.point_topup_id}; điểm vào ví qua dòng sổ {@code TOPUP}
 * có {@code ref_id} = id lần nạp.</p>
 */
@Entity
@Table(name = "point_topups")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointTopup extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    /** {@code null} khi gói đã bị xoá về sau; số điểm vẫn nằm trên chính dòng này. */
    @Column(name = "package_id")
    private Integer packageId;

    @Column(name = "package_name_snapshot", length = 160)
    private String packageNameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 10)
    private PointTopupChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private PointTopupStatus status;

    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "receipt_no", length = 20)
    private String receiptNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private InvoicePaymentMethod paymentMethod;

    @Column(name = "vat_rate_snapshot", precision = 5, scale = 2)
    private BigDecimal vatRateSnapshot;

    /** Phiên bản điều khoản ví đang áp dụng lúc tạo lần nạp (A12-01); {@code null} = lần nạp cũ. */
    @Column(name = "terms_version", length = 32)
    private String termsVersion;

    @Column(name = "paid_points", nullable = false)
    private int paidPoints;

    @Column(name = "bonus_points", nullable = false)
    private int bonusPoints;

    /** W6 (V33): chiến dịch áp lúc tạo lần nạp; {@code bonusPoints} đã gồm {@link #campaignBonusPoints}. */
    @Column(name = "campaign_id")
    private Integer campaignId;

    @Builder.Default
    @Column(name = "campaign_bonus_points", nullable = false)
    private int campaignBonusPoints = 0;

    /** Khoá chống bấm 2 lần ở quầy; UNIQUE theo tổ hợp. {@code null} ở luồng app. */
    @Column(name = "request_key", length = 64)
    private String requestKey;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    /** §7.17: huỷ lần nạp nhầm (VOIDED). */
    @Column(name = "voided_at")
    private LocalDateTime voidedAt;

    @Column(name = "voided_by_user_id")
    private Integer voidedByUserId;

    @Column(name = "void_reason", length = 300)
    private String voidReason;
}
