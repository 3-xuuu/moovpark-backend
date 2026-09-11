package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;

/**
 * GuestOrder â€” ÄÆ¡n Ä‘áº·t vÃ© cá»§a khÃ¡ch vÃ£ng lai (khÃ´ng cáº§n account).
 *
 * WHY báº£ng riÃªng thay vÃ¬ má»Ÿ rá»™ng RegistrationRequest?
 * â†’ RegistrationRequest gáº¯n cháº·t Student + Class (foreign key not null).
 *   Guest order khÃ´ng cÃ³ studentId/classId, cáº§n guestName/guestEmail/guestPhone.
 *   Trá»™n vÃ o 1 báº£ng â†’ nullable FK everywhere â†’ vi pháº¡m data integrity.
 *
 * WHY lÆ°u orderCode?
 * â†’ Cho khÃ¡ch ghi vÃ o ná»™i dung chuyá»ƒn khoáº£n (MOOV-XXXXX) Ä‘á»ƒ Admin Ä‘á»‘i soÃ¡t nhanh.
 *   Unique + human-readable, khÃ´ng dÃ¹ng UUID vÃ¬ khÃ¡ch pháº£i gÃµ tay.
 */
@Entity
@Table(name = "guest_orders")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GuestOrder extends BaseEntity {

    /**
     * MÃ£ Ä‘Æ¡n hÃ ng â€” unique, human-readable, dÃ¹ng lÃ m ná»™i dung chuyá»ƒn khoáº£n.
     * Format: MOOV-{partnerId}-{timestamp5digit}
     */
    @Column(name = "order_code", nullable = false, unique = true, length = 50)
    private String orderCode;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    // â”€â”€â”€â”€ Guest info (no account needed) â”€â”€â”€â”€

    @Nationalized
    @Column(name = "guest_name", nullable = false)
    private String guestName;

    @Column(columnDefinition = "TEXT", name = "guest_phone", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String guestPhone;

    @Column(columnDefinition = "TEXT", name = "guest_email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String guestEmail;

    // â”€â”€â”€â”€ Order details â”€â”€â”€â”€

    /**
     * passType: 1=Entry, 2=Day, 3=Session â€” khá»›p vá»›i CenterKeyConfig.passType
     */
    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", precision = 18, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "total_amount", precision = 18, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    /**
     * WHY default SGD (khÃ´ng pháº£i VND)?
     *   â†’ Äá»“ng bá»™ vá»›i CurrencyResolver.fromCountry(null) fallback.
     *     Thá»±c táº¿ field nÃ y luÃ´n Ä‘Æ°á»£c set explicitly trong createOrder()
     *     tá»« config.getCurrencyCode() â€” default chá»‰ lÃ  safety net.
     */
    @Column(name = "currency_code", length = 3, nullable = false)
    @Builder.Default
    private String currencyCode = "SGD";

    /**
     * NgÃ y khÃ¡ch dá»± Ä‘á»‹nh Ä‘áº¿n trung tÃ¢m â€” dÃ¹ng vÃ©.
     * <p>WHY nullable=true: dá»¯ liá»‡u cÅ© trÆ°á»›c khi thÃªm field nÃ y sáº½ null. Migration
     * tá»± Ä‘á»™ng (ddl-auto=update) khÃ´ng thá»ƒ default cho rows hiá»‡n cÃ³, nÃªn khÃ´ng thá»ƒ NOT NULL.
     * Validation @NotNull Ä‘Ã£ cháº·n á»Ÿ DTO layer cho Ä‘Æ¡n má»›i.</p>
     */
    @Column(name = "visit_date")
    private java.time.LocalDate visitDate;

    // â”€â”€â”€â”€ Bank info snapshot (freeze táº¡i thá»i Ä‘iá»ƒm Ä‘áº·t) â”€â”€â”€â”€

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "bank_account_number", length = 50)
    private String bankAccountNumber;

    @Column(name = "account_holder", length = 100)
    private String accountHolder;

    @Column(name = "bank_qr_url")
    private String bankQrUrl;

    // ──── VAT invoice (optional, filled by admin at confirm time) ────

    @Column(name = "invoice_requested", nullable = false)
    @Builder.Default
    private Boolean invoiceRequested = false;

    @Nationalized
    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "tax_code", length = 50)
    private String taxCode;

    @Nationalized
    @Column(columnDefinition = "TEXT", name = "invoice_address")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceAddress;

    @Column(columnDefinition = "TEXT", name = "invoice_email")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String invoiceEmail;

    /** Ke toan da xuat hoa don VAT that cho yeu cau nay chua (thu cong, ngoai he thong). */
    @Column(name = "invoice_issued", nullable = false)
    @Builder.Default
    private Boolean invoiceIssued = false;

    @Column(name = "invoice_issued_at")
    private java.time.LocalDateTime invoiceIssuedAt;

    // â”€â”€â”€â”€ Status & notes â”€â”€â”€â”€

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private GuestOrderStatus status = GuestOrderStatus.PENDING;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String note;

    /**
     * Source: ghi nháº­n khÃ¡ch Ä‘áº¿n tá»« Ä‘Ã¢u (landing page, ticket page, etc.)
     */
    @Column(length = 100)
    private String source;

    // â”€â”€â”€â”€ Relationships â”€â”€â”€â”€

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€

    @Transient
    public String getPassTypeName() {
        return switch (passType) {
            case 1 -> "Entry Pass";
            case 2 -> "Day Pass";
            case 3 -> "Session Pass";
            default -> "Unknown";
        };
    }

    public void markPaid() {
        if (this.status != GuestOrderStatus.PENDING) {
            throw new IllegalStateException("Cannot mark as paid: current status is " + this.status);
        }
        this.status = GuestOrderStatus.PAID;
    }

    public void confirm() {
        if (this.status != GuestOrderStatus.PAID) {
            throw new IllegalStateException("Cannot confirm: current status is " + this.status);
        }
        this.status = GuestOrderStatus.CONFIRMED;
    }

    public void cancel() {
        if (this.status == GuestOrderStatus.CONFIRMED) {
            throw new IllegalStateException("Cannot cancel a confirmed order.");
        }
        this.status = GuestOrderStatus.CANCELLED;
    }
}
