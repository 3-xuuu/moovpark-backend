package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Hóa đơn (Invoice) — gắn với RegistrationRequest, lưu thông tin thanh toán học phí.
 * PaymentProofUrl: phụ huynh upload ảnh biên lai để partner xác nhận.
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

    @Column(name = "registration_request_id", nullable = false)
    private Integer registrationRequestId;

    @Column(name = "bank_info_id", nullable = false)
    private Integer bankInfoId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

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

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_request_id", insertable = false, updatable = false)
    private RegistrationRequest registrationRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bank_info_id", insertable = false, updatable = false)
    private PartnerBankInfo bankInfo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
