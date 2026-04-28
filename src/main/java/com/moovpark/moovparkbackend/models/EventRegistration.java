package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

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

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", insertable = false, updatable = false)
    private Event event;

    // ──────────────────── Domain Behavior ────────────────────

    public boolean isPending() { return "PENDING".equals(status); }
    public boolean isConfirmed() { return "CONFIRMED".equals(status); }
    public boolean isRejected() { return "REJECTED".equals(status); }
    public boolean isCancelled() { return "CANCELLED".equals(status); }
}
