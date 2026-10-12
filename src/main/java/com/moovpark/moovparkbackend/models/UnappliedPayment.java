package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Khoản tiền đã vào cổng thanh toán nhưng không áp được vào nguồn (đơn đăng ký, phiếu thu...) —
 * xem migration V43 cho lý do.
 *
 * <p>WHY bảng riêng thay vì thêm trạng thái cho {@link TuitionPaymentIntent}? Intent mô tả MỘT link
 * thanh toán và đã có vòng đời PENDING/PAID/CANCELLED rõ ràng; "đã nhận tiền nhưng không áp được" là
 * một sự cố cần người xử lý, có người xử lý, có ghi chú — vòng đời khác hẳn.</p>
 */
@Entity
@Table(name = "unapplied_payments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnappliedPayment {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_RESOLVED = "RESOLVED";

    /** Link đã bị huỷ (đơn xác nhận tay / huỷ) rồi phụ huynh vẫn trả. */
    public static final String REASON_INTENT_CANCELLED = "INTENT_CANCELLED";
    /** Nguồn không còn chờ tiền, hoặc số tiền không khớp — xem số liệu trên dòng để phân biệt. */
    public static final String REASON_NOT_APPLIED = "NOT_APPLIED";

    public static final String RESOLUTION_HANDLED_MANUALLY = "HANDLED_MANUALLY";
    public static final String RESOLUTION_REFUNDED_OUTSIDE = "REFUNDED_OUTSIDE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Node sở hữu intent — ranh giới nhìn thấy của màn kế toán. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "intent_id", nullable = false)
    private Long intentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private TuitionPaymentSourceType sourceType;

    @Column(name = "source_ref_id", nullable = false)
    private Integer sourceRefId;

    /** Nhãn vendor ("PAYOS" | "VNPAY" | "STRIPE"). */
    @Column(name = "provider_tag", nullable = false, length = 20)
    private String providerTag;

    @Column(name = "transaction_id")
    private String transactionId;

    /** Số tiền vendor báo về, ĐƠN VỊ CỦA VENDOR (VND nguyên, Stripe = đơn vị nhỏ nhất của đồng tiền). */
    @Column(name = "paid_amount_vendor", nullable = false)
    private Long paidAmountVendor;

    /** Số tiền intent kỳ vọng, đơn vị hiển thị (xem {@link #currencyCode}). */
    @Column(name = "expected_amount", precision = 18, scale = 2)
    private BigDecimal expectedAmount;

    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(nullable = false, length = 30)
    private String reason;

    @Column(nullable = false, length = 12)
    @Builder.Default
    private String status = STATUS_OPEN;

    @Column(length = 30)
    private String resolution;

    @Column(name = "resolution_note", columnDefinition = "TEXT")
    private String resolutionNote;

    @Column(name = "resolved_by")
    private Integer resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
