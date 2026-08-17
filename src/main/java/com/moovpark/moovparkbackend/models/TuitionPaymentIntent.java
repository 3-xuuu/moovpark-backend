package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * "Khoản chờ thu" học phí qua cổng thanh toán online — xem migration
 * V20260816_03 cho lý do thiết kế đầy đủ (WHY bảng riêng, WHY id dùng làm
 * orderCode, WHY mỗi lần tạo link = 1 dòng mới).
 *
 * <p>Snapshot MỌI thứ {@code confirmInvoice} (luồng tay) cần TRỪ proof ảnh +
 * bankAccountIndex — 2 field đó không có ý nghĩa ở luồng cổng thanh toán
 * (bằng chứng = mã giao dịch cổng, STK nhận tiền do center tự cấu hình trong
 * dashboard vendor, không phải chọn lúc này).</p>
 */
@Entity
@Table(name = "tuition_payment_intents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TuitionPaymentIntent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Nghiệp vụ nào sinh ra intent này — {@code sourceRefId} đổi ý nghĩa theo
     * giá trị này, mirror {@code RevenueLedger.sourceRefId}. Hiện tại
     * {@link TuitionPaymentSourceType} chỉ có REGISTRATION (→ sourceRefId =
     * registration_requests.id) — xem javadoc enum + migration V20260816_03
     * cho lý do tổng quát hoá sớm.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private TuitionPaymentSourceType sourceType;

    @Column(name = "source_ref_id", nullable = false)
    private Integer sourceRefId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TuitionPaymentProvider provider;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    /** Số buổi HS thực mua — mirror ConfirmInvoiceRequest.sessions. Null → BE tự resolve theo lớp. */
    private Integer sessions;

    @Column(columnDefinition = "TEXT")
    private String note;

    // ── Hoá đơn VAT — chốt từ lúc tạo link (webhook không có gì khác để dùng) ──
    @Column(name = "invoice_requested", nullable = false)
    @Builder.Default
    private Boolean invoiceRequested = false;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "tax_code")
    private String taxCode;

    @Column(name = "invoice_address")
    private String invoiceAddress;

    @Column(name = "invoice_email")
    private String invoiceEmail;

    // ── Dữ liệu trả về từ cổng lúc tạo link ──
    @Column(name = "checkout_url", columnDefinition = "TEXT")
    private String checkoutUrl;

    @Column(name = "payment_link_id")
    private String paymentLinkId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TuitionPaymentIntentStatus status = TuitionPaymentIntentStatus.PENDING;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "paid_transaction_id")
    private String paidTransactionId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "created_by")
    private Integer createdBy;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
