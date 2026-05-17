package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * RegistrationRequest — Yêu cầu đăng ký học.
 * <p>
 * Rich Domain: State transitions nằm bên trong entity, không phải Service.
 * Mỗi method enforce business rule riêng, tránh invalid state.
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

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private RegistrationStatus status = RegistrationStatus.PENDING;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String note;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Nationalized
    @Column(name = "rejected_reason")
    private String rejectedReason;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // ──────────────────── Domain Behavior ────────────────────

    /** WHY: Chỉ PENDING mới được duyệt — enforce tại entity, không phải service. */
    public void approve() {
        guardStatus(RegistrationStatus.PENDING, "approve");
        this.status = RegistrationStatus.PAID;
        this.processedAt = LocalDateTime.now();
    }

    public void reject(String reason) {
        guardStatus(RegistrationStatus.PENDING, "reject");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
    }

    /**
     * WHY: ConfirmInvoice là workflow phức tạp nhất — PAID → CONFIRMED.
     * Đánh dấu đã thanh toán + xác nhận vào lớp.
     */
    public void confirmPayment() {
        guardStatus(RegistrationStatus.PAID, "confirm payment for");
        this.status = RegistrationStatus.CONFIRMED;
        this.paidAt = LocalDateTime.now();
        this.confirmedAt = LocalDateTime.now();
    }

    /**
     * Huỷ registration đã CONFIRMED — dùng khi student nghỉ học giữa chừng.
     * <p>
     * <b>WHY tách thành method riêng khỏi {@link #reject(String)}:</b>
     * Hai transition khác hẳn về ý nghĩa nghiệp vụ:
     *  - {@code reject}: PENDING → CANCELLED, từ chối đơn lúc chưa duyệt
     *    (chưa có invoice, chưa enroll, chưa issue pass).
     *  - {@code cancelAfterConfirmed}: CONFIRMED → CANCELLED, huỷ giữa chừng
     *    (đã có invoice, đã enroll, đã issue pass). Caller phải xử lý
     *    side-effect: revoke pass + (tuỳ chính sách) hoàn tiền.
     * Gom 2 cái vào 1 method sẽ làm guard logic phức tạp, dễ chui sai nhánh.
     */
    public void cancelAfterConfirmed(String reason) {
        guardStatus(RegistrationStatus.CONFIRMED, "cancel after confirmation");
        this.status = RegistrationStatus.CANCELLED;
        this.rejectedReason = reason;
        this.processedAt = LocalDateTime.now();
    }

    public boolean isPending() { return this.status == RegistrationStatus.PENDING; }
    public boolean isPaid() { return this.status == RegistrationStatus.PAID; }
    public boolean isConfirmed() { return this.status == RegistrationStatus.CONFIRMED; }
    public boolean isCancelled() { return this.status == RegistrationStatus.CANCELLED; }

    private void guardStatus(RegistrationStatus expected, String action) {
        if (this.status != expected) {
            throw new IllegalStateException(
                    "Cannot %s a registration with status %s (expected %s)."
                            .formatted(action, this.status, expected));
        }
    }

    // ──────────────────── Relationships ────────────────────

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
