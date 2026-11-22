package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * HÃ³a Ä‘Æ¡n (Invoice) â€” gáº¯n vá»›i RegistrationRequest, lÆ°u thÃ´ng tin thanh toÃ¡n há»c phÃ­.
 * PaymentProofUrl: phá»¥ huynh upload áº£nh biÃªn lai Ä‘á»ƒ partner xÃ¡c nháº­n.
 */
@Entity
@Table(name = "invoices")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // nullable sau V20260609 — invoice có thể thuộc registration HOẶC moovpass top-up (XOR).
    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    /** FK đến moov_pass_keys — chỉ set khi invoice thuộc top-up MoovPass. */
    @Column(name = "moov_pass_key_id")
    private Integer moovPassKeyId;

    /** Sale invoice for a public guest ticket order. Exactly one source id is populated. */
    @Column(name = "guest_order_id", unique = true)
    private Integer guestOrderId;

    /** Sale invoice for a paid event registration. Exactly one source id is populated. */
    @Column(name = "event_registration_id", unique = true)
    private Integer eventRegistrationId;

    /** Tuition settled from an existing credit liability; no new cash collection. */
    @Column(name = "tuition_credit_charge_id", unique = true)
    private Integer tuitionCreditChargeId;

    /** Approved session top-up settled entirely from the student's tuition credit. */
    @Column(name = "tuition_credit_topup_id", unique = true)
    private Integer tuitionCreditTopupId;

    /** Credit portion of a mixed receipt; NULL on existing and full-credit receipts. */
    @Column(name = "tuition_credit_amount", precision = 18, scale = 2)
    private BigDecimal tuitionCreditAmount;

    /** Normalized mixed-payment request fingerprint for safe retries. */
    @Column(name = "tuition_credit_payment_hash", length = 64)
    private String tuitionCreditPaymentHash;

    /** Receipt for the additional money collected on a class transfer. */
    @Column(name = "enrollment_transfer_id", unique = true)
    private Integer enrollmentTransferId;

    /** Receipt for one installment collection against a tuition charge; null for other receipt kinds. */
    @Column(name = "installment_charge_id")
    private Integer installmentChargeId;

    /**
     * Hoá đơn / chứng từ của một lần nạp điểm. Theo mô hình doanh thu hiện hành, toàn bộ doanh thu và
     * VAT được ghi lúc nạp; lúc tiêu điểm không tính thuế lần nữa.
     */
    @Column(name = "point_topup_id", unique = true)
    private Integer pointTopupId;

    @Column(name = "partner_id")
    private Integer partnerId;

    /**
     * L5: node đang GIỮ tiền của khoản thu này — khác {@link #partnerId} (người bán) khi
     * chi nhánh bán nhưng tiền vào STK/cổng/quầy của root. CK → chủ STK hiện trên form;
     * tiền mặt → node thu tại quầy; online → chủ merchant của link. NULL = dữ liệu trước V7.
     */
    @Column(name = "custodian_node_id")
    private Integer custodianNodeId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    /** Currency from transaction evidence; NULL means unknown legacy/source currency. */
    @Column(name = "currency_code", length = 3)
    private String currencyCode;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private InvoiceStatus status = InvoiceStatus.PENDING;

    @Column(name = "payment_proof_url")
    private String paymentProofUrl;

    @Column(name = "payment_uploaded_at")
    private LocalDateTime paymentUploadedAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    /**
     * WHY 2 cột này thay vì tái dụng paymentProofUrl?
     * -> Invoice xác nhận qua cổng thanh toán (PayOS...) không có ẢNH chứng từ
     *    — bằng chứng là mã giao dịch phía cổng. Null nếu confirm bằng luồng
     *    tay (paymentProofUrl mới có giá trị) — 2 nhánh loại trừ nhau, xem
     *    RegistrationServiceImpl.applyConfirmedPayment.
     */
    @Column(name = "payment_provider", length = 20)
    private String paymentProvider;

    @Column(name = "payment_reference")
    private String paymentReference;

    /**
     * Tiền vào bằng đường nào — BANK_TRANSFER | CASH | PAYOS | VNPAY | STRIPE
     * (V20260914_01, docs/COLLECTION_HUB_PLAN.md đợt A). Online trùng
     * {@link #paymentProvider}; null = invoice cũ không có chứng cứ (UI hiện "không rõ").
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private InvoicePaymentMethod paymentMethod;

    /** users.id của staff bấm xác nhận. NULL = webhook cổng tự động. */
    @Column(name = "confirmed_by")
    private Integer confirmedBy;

    /** Người thực chuyển tiền (PH tự khai hoặc staff gõ từ sao kê). Null ở luồng cổng. */
    @Embedded
    private PaymentSenderInfo sender;

    // ──────────────────────────────────────────────────────────────────
    // VAT-invoice export (xuất hóa đơn) — MVP: chỉ lưu yêu cầu + pháp nhân.
    //   invoice_requested=false -> khách không yêu cầu. Mirror InvoiceSubscription.
    // ──────────────────────────────────────────────────────────────────
    @Column(name = "invoice_requested", nullable = false)
    @Builder.Default
    private Boolean invoiceRequested = false;

    @Column(name = "invoice_requested_at")
    private LocalDateTime invoiceRequestedAt;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "tax_code")
    private String taxCode;

    @Column(columnDefinition = "TEXT", name = "invoice_address")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceAddress;

    /** Email kế toán nhận HĐ VAT — có thể khác email phụ huynh. */
    @Column(columnDefinition = "TEXT", name = "invoice_email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceEmail;

    /** NONE | PENDING | ISSUED | FAILED — mirrors subscription invoice workflow. */
    @Column(name = "einvoice_status", nullable = false, length = 20)
    @Builder.Default
    private String einvoiceStatus = "NONE";

    @Column(name = "vat_rate", precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Column(name = "vat_amount", precision = 18, scale = 2)
    private BigDecimal vatAmount;

    @Column(name = "einvoice_number", length = 100)
    private String einvoiceNumber;

    @Column(name = "einvoice_issued_at")
    private LocalDateTime einvoiceIssuedAt;

    /** Number of the e-invoice this one replaces after a VAT reissue (TC-E-03); null when never reissued. */
    @Column(name = "einvoice_replaces_number", length = 100)
    private String einvoiceReplacesNumber;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by")
    private Integer cancelledBy;

    @PrePersist
    private void initializeEinvoiceStatus() {
        if (Boolean.TRUE.equals(invoiceRequested)
                && (einvoiceStatus == null || "NONE".equals(einvoiceStatus))) {
            einvoiceStatus = "PENDING";
        } else if (einvoiceStatus == null) {
            einvoiceStatus = "NONE";
        }
    }

    /**
     * WHY: Snapshot thÃ´ng tin bank táº¡i thá»i Ä‘iá»ƒm táº¡o invoice â€” Ä‘áº£m báº£o audit trail
     * ngay cáº£ khi partner thay Ä‘á»•i bank info sau Ä‘Ã³. Thay tháº¿ FK bank_info_id.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_info_snapshot", columnDefinition = "TEXT")
    private BankAccount bankInfoSnapshot;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_request_id", insertable = false, updatable = false)
    private RegistrationRequest registrationRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moov_pass_key_id", insertable = false, updatable = false)
    private MoovPassKey moovPassKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
