package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 1 dòng hoa hồng — SAAS_INVOICE (1 lần) hoặc FRANCHISE_ROYALTY (theo tháng).
 *
 * WHY snapshot commissionPercent + baseAmount thay vì tính lại từ AffiliateRule?
 * -> Rule là append-only, có thể đổi % sau đó. Snapshot tại lúc accrue đảm bảo
 *    dòng hoa hồng này KHÔNG BAO GIỜ đổi số dù rule tương lai thay đổi — đúng
 *    yêu cầu "đổi % chỉ áp dụng giao dịch phát sinh sau".
 *
 * WHY commissionAmount cho phép âm?
 * -> Chừa chỗ cho CLAWBACK (hoàn tiền/chargeback ngân hàng cưỡng chế) mà không
 *    cần đổi schema sau này — mirror RevenueLedger.grossAmount (reversal âm).
 */
@Entity
@Table(name = "affiliate_commissions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateCommission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "affiliate_id", nullable = false)
    private Long affiliateId;

    /** NULL với MANUAL_ADJUSTMENT không gắn khách cụ thể (vd thưởng chiến dịch). */
    @Column(name = "referral_id")
    private Long referralId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private AffiliateCommissionSourceType sourceType;

    /**
     * invoice_subscriptions.id (SAAS_INVOICE) hoặc royalty_periods.id
     * (FRANCHISE_ROYALTY). NULL với MANUAL_ADJUSTMENT — không đến từ chứng từ nào.
     */
    @Column(name = "source_ref_id")
    private Long sourceRefId;

    /** 'YYYY-MM' — chỉ FRANCHISE_ROYALTY. NULL cho SAAS_INVOICE (luôn 1 lần). */
    @Column(name = "period", length = 7)
    private String period;

    /** Cơ sở tính hoa hồng: SaaS = invoice.totalAmount thực thu; Franchise = royalty fee_amount đã thu. */
    @Column(name = "base_amount", nullable = false)
    private Long baseAmount;

    /** % revenue-share MoovPark thu (vd 5.00) — chỉ FRANCHISE_ROYALTY, NULL cho SAAS_INVOICE. */
    @Column(name = "revenue_share_percent", precision = 5, scale = 2)
    private BigDecimal revenueSharePercent;

    @Column(name = "commission_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionPercent;

    @Column(name = "commission_amount", nullable = false)
    private Long commissionAmount;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private AffiliateCommissionStatus status = AffiliateCommissionStatus.HOLD;

    /** Mốc admin mới được duyệt chi. Hiện tại = createdAt (không có luồng hoàn tiền SaaS). */
    @Column(name = "hold_until")
    private LocalDateTime holdUntil;

    @Column(name = "payout_id")
    private Long payoutId;

    /**
     * Lý do — BẮT BUỘC với MANUAL_ADJUSTMENT (dòng tay không có invoice để truy
     * ngược nên phải tự mang dấu vết), NULL với 2 nguồn tự động.
     */
    @Column(name = "note", length = 255)
    private String note;

    /** userId SYSTEM_ADMIN đã tạo dòng tay. NULL với 2 nguồn tự động. */
    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
