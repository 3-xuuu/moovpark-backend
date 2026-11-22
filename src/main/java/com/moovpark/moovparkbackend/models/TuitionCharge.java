package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * TuitionCharge — khoản học phí THẬT phụ huynh phải trả cho 1 registration.
 * Xem migration V20260905_08 + docs/TUITION_PLAN.md §3.1/§4.
 * <p>
 * Schema có từ Pha 1 nhưng CHƯA có service nào ghi/đọc bảng này — Pha 2 mới
 * nối vào luồng duyệt đăng ký (sinh charge) + payment-intent (thu tiền).
 * Snapshot MỌI thứ tại lúc tạo (tên lớp/gói, số buổi, giá) — plan có thể đã
 * đóng version, lớp có thể đã đổi tên, không join ngược lại.
 */
@Entity
@Table(name = "tuition_charges")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TuitionCharge extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "registration_request_id", nullable = false)
    private Integer registrationRequestId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    /** Null = charge tạo tay (staff tự gõ số tiền, không qua TuitionPlan). */
    @Column(name = "tuition_plan_id")
    private Integer tuitionPlanId;

    @Column(name = "class_name_snapshot", length = 255)
    private String classNameSnapshot;

    @Column(name = "plan_name_snapshot", length = 255)
    private String planNameSnapshot;

    private Integer sessions;

    @Column(name = "base_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal baseAmount;

    @Column(name = "discount_amount", nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "discount_reason", length = 255)
    private String discountReason;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private TuitionChargeStatus status = TuitionChargeStatus.DRAFT;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    /** Last payment reminder sent for this charge; the cooldown in TuitionReminderService reads it (TC-E-04). */
    @Column(name = "last_reminded_at")
    private LocalDateTime lastRemindedAt;

    @Column(name = "invoice_id")
    private Integer invoiceId;

    @Column(name = "created_by")
    private Integer createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registration_request_id", insertable = false, updatable = false)
    private RegistrationRequest registrationRequest;

    @Transient
    public boolean isPaid() {
        return status == TuitionChargeStatus.PAID;
    }
}
