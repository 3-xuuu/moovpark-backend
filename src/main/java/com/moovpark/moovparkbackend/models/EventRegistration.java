package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * EventRegistration — Lan dang ky tham gia event tu visitor.
 *
 * WHY tach bang rieng (khong reuse Consultation hoac Order)?
 *   → Consultation = tu van chung chung (chua biet vao event nao). Order = mua
 *     ticket co gia. EventRegistration = dang ky 1 event cu the (free hoac paid),
 *     can track capacity → schema khac han, tach bang clean nhat.
 *
 * WHY luu partner_id du da co event_id?
 *   → Denormalize cho query admin scope theo partner nhanh:
 *     "Tat ca registrations cua partner toi" → 1 cot WHERE thay vi JOIN events.
 *     Cost: extra column NULL safety = gan zero. Benefit: index hieu qua hon.
 *
 * Status flow:
 *   PENDING (visitor submit) → CONFIRMED (admin approve) → tang Event.currentBookings
 *                            → REJECTED (admin tu choi) → khong thay doi counter
 *   CONFIRMED → CANCELLED (huy sau khi da approve) → giam Event.currentBookings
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

    /** Denormalized — admin filter by partner nhanh. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Nationalized
    @Column(name = "customer_name", nullable = false)
    private String customerName;

    /** SDT la kenh lien lac chinh o thi truong VN. */
    @Column(name = "customer_phone", nullable = false, length = 50)
    private String customerPhone;

    @Column(name = "customer_email", length = 255)
    private String customerEmail;

    /**
     * So nguoi tham gia (vd phu huynh dan 2 con). Default 1.
     * Cap 10 o service layer de chong abuse.
     */
    @Column(name = "number_of_people", nullable = false)
    @Builder.Default
    private Integer numberOfPeople = 1;

    /** Ghi chu cua visitor: "be co di ung lac", "muon dang ky kem ban"... */
    @Nationalized
    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String notes;

    /**
     * Status: PENDING | CONFIRMED | REJECTED | CANCELLED.
     *
     * WHY String enum thay vi @Enumerated?
     *   → Cung pattern voi cac feature khac (Testimonial.source). De doc trong DB,
     *     khong bi loi khi Java enum doi sau nay.
     */
    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "PENDING";

    /** Ly do reject — chi co value khi status=REJECTED. */
    @Nationalized
    @Column(name = "rejection_reason", columnDefinition = "NVARCHAR(500)")
    private String rejectionReason;

    // ──────────────────── Ticket QR (phat sinh khi approve) ────────────────────

    /**
     * Ma ve duy nhat — vd "EVT-12-04823". Sinh khi admin approve, dung lam
     * payload trong QR + path param trong public ticket URL.
     *
     * WHY tach voi MoovPass keyCode (10 ky tu)?
     *   → Event ticket khac MoovPass key — prefix "EVT-" giup reception scanner
     *     phan biet nhanh, route sang endpoint dung. Code chua eventId de admin
     *     debug nhanh (vd thay "EVT-12-..." biet ngay thuoc event #12).
     */
    @Column(name = "ticket_code", length = 20, unique = true)
    private String ticketCode;

    /**
     * QR code base64 (PNG) — generate qua QRCodeService.
     * WHY @JsonIgnore? Payload base64 dai (~2KB) — admin list khong can preview,
     *   chi load khi click view ticket. Avoid bloated JSON response.
     */
    @JsonIgnore
    @Column(name = "qr_code_data", columnDefinition = "NVARCHAR(MAX)")
    private String qrCodeData;

    /**
     * Snapshot doanh thu tai approve-time = event.price * numberOfPeople.
     *
     * WHY snapshot khong query lai event.price:
     *   → Admin co the doi gia event sau khi co registration confirmed (vd
     *     promotion thay doi). Revenue historical phai immutable → snapshot
     *     gia thuc te khach tra tai thoi diem confirm.
     *   → NULL = registration tu trao Event mien phi (price chua dat hoac = 0).
     */
    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    /**
     * Thoi diem chuyen PENDING -> CONFIRMED (revenue recognition).
     *
     * WHY tach voi checked_in_at:
     *   → confirmed_at = revenue accounting (financial timeline).
     *     checked_in_at = ops metric (gate scan timeline). 2 khai niem khac han.
     *   → Revenue page filter theo confirmed_at giong Invoice → consistent.
     */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    /** Lan dau staff quet QR — null = chua check-in. */
    @Column(name = "checked_in_at")
    private LocalDateTime checkedInAt;

    /**
     * So nguoi da check-in. Khi nhom 4 nguoi dang ky → staff co the quet 1 lan
     * cho ca nhom hoac quet 4 lan rai rac → count tang dan. <= numberOfPeople.
     */
    @Column(name = "checked_in_count", nullable = false)
    @Builder.Default
    private Integer checkedInCount = 0;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", insertable = false, updatable = false)
    private Event event;

    // ──────────────────── Domain Behavior ────────────────────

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
}
