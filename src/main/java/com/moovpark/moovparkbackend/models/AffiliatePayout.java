package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Chi tiền gộp nhiều {@link AffiliateCommission} cùng affiliate + cùng currency.
 * P2 (admin panel) mới thao tác bảng này — P1 chỉ tạo schema, chưa có service.
 */
@Entity
@Table(name = "affiliate_payouts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliatePayout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "affiliate_id", nullable = false)
    private Long affiliateId;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    /** Tổng GỘP (sum commissionAmount) — KHÔNG đổi ý nghĩa khi thêm khấu trừ thuế.
     * Đây cũng là con số "CHI — hoa hồng" trên /admin/system/revenue: MoovPark
     * chi hộ phần thuế cho KOL chứ không giữ lại, nên chi phí nền tảng không đổi. */
    @Column(name = "total_amount", nullable = false)
    private Long totalAmount;

    /** % khấu trừ thuế áp dụng — snapshot từ AffiliateAccount.withholdingPercent lúc tạo payout. */
    @Column(name = "withholding_percent", nullable = false)
    @Builder.Default
    private java.math.BigDecimal withholdingPercent = java.math.BigDecimal.ZERO;

    /** totalAmount × withholdingPercent / 100, làm tròn xuống. */
    @Column(name = "withholding_amount", nullable = false)
    @Builder.Default
    private Long withholdingAmount = 0L;

    /** SỐ THỰC SỰ CHUYỂN KHOẢN = totalAmount − withholdingAmount. */
    @Column(name = "net_amount", nullable = false)
    private Long netAmount;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT | PAID

    /** Snapshot STK KOL lúc chi — mã hoá at rest như cột gốc trên AffiliateAccount. */
    @Column(name = "bank_info_snapshot", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String bankInfoSnapshot;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "admin_id")
    private Integer adminId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
