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

    /**
     * L5: node sở hữu cấu hình cổng đã tạo link (= merchant nhận tiền). Có thể khác
     * {@link #partnerId} khi chi nhánh dùng cổng của root. Ghi lúc tạo link để (1) hoá
     * đơn biết tiền đang nằm ở merchant nào, (2) job đối soát tra đúng merchant kể cả khi
     * uỷ quyền đổi giữa chừng. NULL = intent tạo trước V7.
     */
    @Column(name = "gateway_partner_id")
    private Integer gatewayPartnerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TuitionPaymentProvider provider;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    /**
     * ISO 4217 của {@link #amount} — snapshot LÚC TẠO LINK (V20260907_01).
     *
     * <p><b>WHY không đọc lại từ charge/registration/guest_order lúc đối soát?</b>
     * Center đổi bảng giá sau khi phụ huynh đã mở link là chuyện bình thường; đọc
     * ngược thì ta so khớp bằng đồng tiền MỚI trong khi vendor báo về theo đồng tiền
     * CŨ — số tiền lệch 100 lần mà nhìn như "amount mismatch" vô cớ.</p>
     *
     * <p>Mặc định VND cho mọi dữ liệu cũ: trước 2026-09-07 chỉ có PayOS/VNPAY và cả
     * hai chỉ thu VND.</p>
     */
    @Column(name = "currency_code", nullable = false, length = 3)
    @Builder.Default
    private String currencyCode = "VND";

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

    @Column(columnDefinition = "TEXT", name = "invoice_address")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceAddress;

    @Column(columnDefinition = "TEXT", name = "invoice_email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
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

    /**
     * TTL vận hành cho dedupe (Pha 2, docs/TUITION_PLAN.md §7.3) — KHÔNG phải
     * hạn thật của link phía vendor (PayOS/VNPAY không trả field này về, xem
     * TuitionCheckoutResult). Chỉ để "đã có intent PENDING còn dùng được
     * không" trước khi quyết định trả lại link cũ hay tạo link mới; hết hạn
     * theo cột này không có nghĩa link vendor đã thật sự chết, chỉ là ngưỡng
     * an toàn để không phát lại 1 link có thể đã hết hạn phía vendor.
     */
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "created_by")
    private Integer createdBy;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
