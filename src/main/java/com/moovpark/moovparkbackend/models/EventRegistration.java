package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * EventRegistration â€” Lan dang ky tham gia event tu visitor.
 *
 * WHY tach bang rieng (khong reuse Consultation hoac Order)?
 *   â†’ Consultation = tu van chung chung (chua biet vao event nao). Order = mua
 *     ticket co gia. EventRegistration = dang ky 1 event cu the (free hoac paid),
 *     can track capacity â†’ schema khac han, tach bang clean nhat.
 *
 * WHY luu partner_id du da co event_id?
 *   â†’ Denormalize cho query admin scope theo partner nhanh:
 *     "Tat ca registrations cua partner toi" â†’ 1 cot WHERE thay vi JOIN events.
 *     Cost: extra column NULL safety = gan zero. Benefit: index hieu qua hon.
 *
 * Status flow:
 *   PENDING (visitor submit) â†’ CONFIRMED (admin approve) â†’ tang Event.currentBookings
 *                            â†’ REJECTED (admin tu choi) â†’ khong thay doi counter
 *   CONFIRMED â†’ CANCELLED (huy sau khi da approve) â†’ giam Event.currentBookings
 */
@Entity
@Table(name = "event_registrations")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EventRegistration extends BaseEntity {

    @Column(name = "event_id", nullable = false)
    private Integer eventId;

    /** Denormalized â€” admin filter by partner nhanh. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Nationalized
    @Column(name = "customer_name", nullable = false)
    private String customerName;

    /** SDT la kenh lien lac chinh o thi truong VN. */
    /** Mã hoá at rest — search đi qua {@link #customerPhoneHash}/{@link #customerPhoneTail}. */
    @Column(name = "customer_phone", nullable = false, columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String customerPhone;

    /** HMAC-SHA256(chữ số SĐT) — khớp chính xác. NULL = row cũ chưa backfill. */
    @Column(name = "customer_phone_hash", length = 64)
    private String customerPhoneHash;

    /** 4 số cuối plaintext — khớp đuôi số. */
    @Column(name = "customer_phone_tail", length = 8)
    private String customerPhoneTail;

    /** Mã hoá at rest — search khớp email chính xác qua {@link #customerEmailHash}. */
    @Column(name = "customer_email", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String customerEmail;

    @Column(name = "customer_email_hash", length = 64)
    private String customerEmailHash;

    /**
     * So nguoi tham gia (vd phu huynh dan 2 con). Default 1.
     * Cap 10 o service layer de chong abuse.
     */
    @Column(name = "number_of_people", nullable = false)
    @Builder.Default
    private Integer numberOfPeople = 1;

    /** Ghi chu cua visitor: "be co di ung lac", "muon dang ky kem ban"... */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String notes;

    /**
     * Status: PENDING | CONFIRMED | REJECTED | CANCELLED.
     *
     * WHY String enum thay vi @Enumerated?
     *   â†’ Cung pattern voi cac feature khac (Testimonial.source). De doc trong DB,
     *     khong bi loi khi Java enum doi sau nay.
     */
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "PENDING";

    /** Ly do reject â€” chi co value khi status=REJECTED. */
    @Nationalized
    @Column(name = "rejection_reason", columnDefinition = "VARCHAR(500)")
    private String rejectionReason;

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Ticket QR (phat sinh khi approve) â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /**
     * Ma ve duy nhat â€” vd "EVT-12-04823". Sinh khi admin approve, dung lam
     * payload trong QR + path param trong public ticket URL.
     *
     * WHY tach voi MoovPass keyCode (10 ky tu)?
     *   â†’ Event ticket khac MoovPass key â€” prefix "EVT-" giup reception scanner
     *     phan biet nhanh, route sang endpoint dung. Code chua eventId de admin
     *     debug nhanh (vd thay "EVT-12-..." biet ngay thuoc event #12).
     */
    @Column(name = "ticket_code", length = 20, unique = true)
    private String ticketCode;

    /**
     * QR code base64 (PNG) â€” generate qua QRCodeService.
     * WHY @JsonIgnore? Payload base64 dai (~2KB) â€” admin list khong can preview,
     *   chi load khi click view ticket. Avoid bloated JSON response.
     */
    @JsonIgnore
    @Column(name = "qr_code_data", columnDefinition = "TEXT")
    private String qrCodeData;

    /**
     * Snapshot doanh thu tai approve-time = event.price * numberOfPeople.
     *
     * WHY snapshot khong query lai event.price:
     *   â†’ Admin co the doi gia event sau khi co registration confirmed (vd
     *     promotion thay doi). Revenue historical phai immutable â†’ snapshot
     *     gia thuc te khach tra tai thoi diem confirm.
     *   â†’ NULL = registration tu trao Event mien phi (price chua dat hoac = 0).
     */
    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    /**
     * Thoi diem chuyen PENDING -> CONFIRMED (revenue recognition).
     *
     * WHY tach voi checked_in_at:
     *   â†’ confirmed_at = revenue accounting (financial timeline).
     *     checked_in_at = ops metric (gate scan timeline). 2 khai niem khac han.
     *   â†’ Revenue page filter theo confirmed_at giong Invoice â†’ consistent.
     */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    /** Lan dau staff quet QR â€” null = chua check-in. */
    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    /**
     * So nguoi da check-in. Khi nhom 4 nguoi dang ky â†’ staff co the quet 1 lan
     * cho ca nhom hoac quet 4 lan rai rac â†’ count tang dan. <= numberOfPeople.
     */
    @Column(name = "checked_in_count", nullable = false)
    @Builder.Default
    private Integer checkedInCount = 0;

    // ──── VAT invoice (optional, filled by admin at approve time) ────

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
    private LocalDateTime invoiceIssuedAt;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", insertable = false, updatable = false)
    private Event event;

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    public boolean isPending() { return "PENDING".equals(status); }
    public boolean isConfirmed() { return "CONFIRMED".equals(status); }
    public boolean isRejected() { return "REJECTED".equals(status); }
    public boolean isCancelled() { return "CANCELLED".equals(status); }

    /** True khi tat ca thanh vien trong nhom da check-in. */
    @Transient
    public boolean isFullyCheckedIn() {
        return checkedInCount != null && numberOfPeople != null
                && checkedInCount >= numberOfPeople;
    }

    /** So nguoi con lai chua check-in. >= 0. */
    @Transient
    public int getRemainingCheckIns() {
        int total = numberOfPeople == null ? 0 : numberOfPeople;
        int done = checkedInCount == null ? 0 : checkedInCount;
        return Math.max(0, total - done);
    }

    @PrePersist
    @PreUpdate
    void syncContactIndex() {
        var phoneIndex = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.instance();
        if (phoneIndex != null) {
            this.customerPhoneHash = phoneIndex.hash(customerPhone);
            this.customerPhoneTail = com.moovpark.moovparkbackend.utils.PhoneBlindIndex.tail(customerPhone);
        }
        var idIndex = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (idIndex != null) this.customerEmailHash = idIndex.hash(customerEmail);
    }

}
