package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * RegistrationRequest â€” YÃªu cáº§u Ä‘Äƒng kÃ½ há»c.
 * <p>
 * Rich Domain: State transitions náº±m bÃªn trong entity, khÃ´ng pháº£i Service.
 * Má»—i method enforce business rule riÃªng, trÃ¡nh invalid state.
 */
@Entity
@Table(name = "registration_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "partner_id")
    private Integer partnerId;

    /** Lead nguồn (nếu đơn sinh từ convert của SALES). Null với đơn phụ huynh tự đăng ký. */
    @Column(name = "lead_id")
    private Integer leadId;

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private RegistrationStatus status = RegistrationStatus.PENDING;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Nationalized
    @Column(name = "rejected_reason")
    private String rejectedReason;

    /** Hạn giữ chỗ của đơn đã duyệt chờ tiền; null = không hết hạn. */
    @Column(name = "hold_expires_at")
    private LocalDateTime holdExpiresAt;

    /** Lúc đơn đang chờ được mời nhận chỗ trống; null = chưa được mời. */
    @Column(name = "waitlist_offered_at")
    private LocalDateTime waitlistOfferedAt;

    /** Hạn nhận lời mời; quá hạn mà chưa nhận thì đơn EXPIRED và chỗ chuyển cho người kế. */
    @Column(name = "waitlist_offer_expires_at")
    private LocalDateTime waitlistOfferExpiresAt;

    /** Policy đã resolve tại lúc tạo đơn. Không đổi khi policy trung tâm đổi về sau. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "policy_snapshot", columnDefinition = "jsonb")
    private JsonNode policySnapshot;

    /** Các academic_policies PUBLISHED đã merge để tạo snapshot, theo ROOT → BRANCH → COURSE. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "policy_source_ids", columnDefinition = "jsonb")
    private JsonNode policySourceIds;

    /** SHA-256 ổn định của snapshot; client dùng để xác nhận đúng bản điều khoản đang xem. */
    @Column(name = "terms_version", length = 64)
    private String termsVersion;

    /** Điều khoản có cấu trúc tại lúc tạo đơn; hiện bằng policy snapshot, sẵn sàng cho renderer đa ngôn ngữ H3. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "terms_snapshot", columnDefinition = "jsonb")
    private JsonNode termsSnapshot;

    @Column(name = "terms_accepted_at")
    private LocalDateTime termsAcceptedAt;

    @Column(name = "terms_accepted_by")
    private Integer termsAcceptedBy;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /** WHY: Chá»‰ PENDING má»›i Ä‘Æ°á»£c duyá»‡t â€” enforce táº¡i entity, khÃ´ng pháº£i service. */
    public void approve() {
        approve(null);
    }

    /** @param holdExpiresAt hạn giữ chỗ chờ tiền; null = không hết hạn. */
    public void approve(LocalDateTime holdExpiresAt) {
        guardStatus(RegistrationStatus.PENDING, "approve");
        this.status = RegistrationStatus.PAID;
        this.processedAt = LocalDateTime.now();
        this.holdExpiresAt = holdExpiresAt;
    }

    /**
     * Quá hạn giữ chỗ mà chưa trả tiền: nhả chỗ. Khác {@link #cancelAwaitingPayment(String)} (người của trung tâm chủ
     * động huỷ, có lý do) — ở đây là hệ thống tự hết hạn, nên thống kê tách riêng được.
     */
    public void expire() {
        guardStatus(RegistrationStatus.PAID, "expire an unpaid");
        this.status = RegistrationStatus.EXPIRED;
        this.processedAt = LocalDateTime.now();
    }

    /** Mời nhận chỗ trống: giữ chỗ cho đơn này tới {@code expiresAt}. */
    public void offerSeat(LocalDateTime expiresAt) {
        guardStatus(RegistrationStatus.WAITLISTED, "offer a seat to");
        if (this.waitlistOfferExpiresAt != null) {
            throw new IllegalStateException("This waitlisted registration already has an open offer.");
        }
        this.waitlistOfferedAt = LocalDateTime.now();
        this.waitlistOfferExpiresAt = expiresAt;
    }

    /** Lời mời còn hiệu lực (đã mời, chưa quá hạn). */
    public boolean hasLiveOffer(LocalDateTime now) {
        return this.status == RegistrationStatus.WAITLISTED
                && this.waitlistOfferExpiresAt != null && this.waitlistOfferExpiresAt.isAfter(now);
    }

    /** Phụ huynh nhận chỗ: thành đơn đã duyệt chờ tiền, giữ chỗ tới {@code holdExpiresAt}. */
    public void acceptOffer(LocalDateTime holdExpiresAt) {
        guardStatus(RegistrationStatus.WAITLISTED, "accept the offer of");
        if (!hasLiveOffer(LocalDateTime.now())) {
            throw new IllegalStateException("There is no open seat offer for this registration.");
        }
        this.status = RegistrationStatus.PAID;
        this.processedAt = LocalDateTime.now();
        this.holdExpiresAt = holdExpiresAt;
        this.waitlistOfferExpiresAt = null;
    }

    /** Phụ huynh từ chối chỗ được mời: rời hàng chờ. */
    public void declineOffer(String reason) {
        guardStatus(RegistrationStatus.WAITLISTED, "decline the offer of");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
        this.waitlistOfferExpiresAt = null;
    }

    /** Lời mời quá hạn mà không nhận: chỗ chuyển cho người kế. */
    public void lapseOffer() {
        guardStatus(RegistrationStatus.WAITLISTED, "lapse the offer of");
        this.status = RegistrationStatus.EXPIRED;
        this.processedAt = LocalDateTime.now();
        this.waitlistOfferExpiresAt = null;
    }

    /** Gia hạn giữ chỗ cho đơn đang chờ tiền. */
    public void extendHold(LocalDateTime newExpiry) {
        guardStatus(RegistrationStatus.PAID, "extend the seat hold of");
        this.holdExpiresAt = newExpiry;
    }

    public void reject(String reason) {
        // Đơn đang chờ chỗ cũng từ chối / rút được (bỏ khỏi hàng chờ).
        if (this.status != RegistrationStatus.WAITLISTED) guardStatus(RegistrationStatus.PENDING, "reject");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
    }

    /**
     * WHY: ConfirmInvoice lÃ  workflow phá»©c táº¡p nháº¥t â€” PAID â†’ CONFIRMED.
     * ÄÃ¡nh dáº¥u Ä‘Ã£ thanh toÃ¡n + xÃ¡c nháº­n vÃ o lá»›p.
     */
    public void confirmPayment() {
        guardStatus(RegistrationStatus.PAID, "confirm payment for");
        this.status = RegistrationStatus.CONFIRMED;
        this.paidAt = LocalDateTime.now();
        this.confirmedAt = LocalDateTime.now();
    }

    /**
     * Huá»· registration Ä‘Ã£ CONFIRMED â€” dÃ¹ng khi student nghá»‰ há»c giá»¯a chá»«ng.
     * <p>
     * <b>WHY tÃ¡ch thÃ nh method riÃªng khá»i {@link #reject(String)}:</b>
     * Hai transition khÃ¡c háº³n vá» Ã½ nghÄ©a nghiá»‡p vá»¥:
     *  - {@code reject}: PENDING â†’ CANCELLED, tá»« chá»‘i Ä‘Æ¡n lÃºc chÆ°a duyá»‡t
     *    (chÆ°a cÃ³ invoice, chÆ°a enroll, chÆ°a issue pass).
     *  - {@code cancelAfterConfirmed}: CONFIRMED â†’ CANCELLED, huá»· giá»¯a chá»«ng
     *    (Ä‘Ã£ cÃ³ invoice, Ä‘Ã£ enroll, Ä‘Ã£ issue pass). Caller pháº£i xá»­ lÃ½
     *    side-effect: revoke pass + (tuá»³ chÃ­nh sÃ¡ch) hoÃ n tiá»n.
     * Gom 2 cÃ¡i vÃ o 1 method sáº½ lÃ m guard logic phá»©c táº¡p, dá»… chui sai nhÃ¡nh.
     */
    public void cancelAfterConfirmed(String reason) {
        guardStatus(RegistrationStatus.CONFIRMED, "cancel after confirmation");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
    }

    /**
     * Huỷ đơn đã duyệt mà chưa thu tiền (PAID = "đã duyệt, chờ tiền") — phụ huynh không trả, hoặc trung tâm đổi ý.
     * Trước đây trạng thái này là ngõ cụt: không huỷ, không xoá, không hết hạn.
     * <p>Khác {@link #reject(String)} (PENDING chưa duyệt) và {@link #cancelAfterConfirmed(String)} (đã thu tiền, đã
     * vào lớp): ở đây CHƯA có hoá đơn, CHƯA vào lớp, CHƯA có thẻ — nhưng có thể đã có phiếu thu và link thanh toán
     * cần dọn (xem {@code RegistrationPaymentCleanup}).</p>
     */
    public void cancelAwaitingPayment(String reason) {
        guardStatus(RegistrationStatus.PAID, "cancel an unpaid");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
    }

    public boolean isPending() { return this.status == RegistrationStatus.PENDING; }
    public boolean isPaid() { return this.status == RegistrationStatus.PAID; }
    public boolean isConfirmed() { return this.status == RegistrationStatus.CONFIRMED; }
    public boolean isCancelled() { return this.status == RegistrationStatus.CANCELLED; }
    public boolean isExpired() { return this.status == RegistrationStatus.EXPIRED; }
    public boolean isWaitlisted() { return this.status == RegistrationStatus.WAITLISTED; }

    private void guardStatus(RegistrationStatus expected, String action) {
        if (this.status != expected) {
            throw new IllegalStateException(
                    "Cannot %s a registration with status %s (expected %s)."
                            .formatted(action, this.status, expected));
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Relationships â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
