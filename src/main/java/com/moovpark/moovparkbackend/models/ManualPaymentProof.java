package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ManualPaymentProof — phụ huynh chuyển khoản tay + upload ảnh khi trung tâm
 * CHƯA connect cổng thanh toán (PayOS/VNPAY/Stripe), staff xác nhận thủ công.
 * Xem migration V20260907_03.
 *
 * <p>Dùng lại {@link TuitionPaymentSourceType} (TUITION_CHARGE | MOOVPASS_TOPUP)
 * thay vì enum riêng — cùng một nguồn tiền, chỉ khác đường xác nhận (cổng tự
 * động vs ảnh + người duyệt). KHÔNG dùng chung bảng
 * {@code tuition_payment_intents}: bảng đó gắn chặt với 1 vendor thật
 * (provider.toVendorAmount() của từng gateway), không có "gateway" nào cho
 * luồng tay.</p>
 */
@Entity
@Table(name = "manual_payment_proofs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ManualPaymentProof extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 30)
    private TuitionPaymentSourceType sourceType;

    @Column(name = "source_ref_id", nullable = false)
    private Integer sourceRefId;

    /** Partner của NGUỒN (charge/top-up) — có thể là zone. Dùng để hiển thị/đối soát. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /**
     * Partner SỞ HỮU tài khoản nhận tiền — người duy nhất xem được sao kê, nên là
     * người duyệt. Bằng {@link #partnerId} khi zone tự thu bằng STK riêng; bằng root
     * khi zone chưa khai STK (fallback). Xem V20260907_04.
     */
    @Column(name = "bank_owner_partner_id")
    private Integer bankOwnerPartnerId;

    @Column(name = "parent_id")
    private Integer parentId;

    /** Snapshot số tiền phải trả tại thời điểm nộp — đọc từ nguồn, KHÔNG nhận từ client. */
    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    /** STK trung tâm đã hiện cho phụ huynh lúc nộp — snapshot, mirror Invoice.bankInfoSnapshot. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_account_snapshot", columnDefinition = "TEXT")
    private BankAccount bankAccountSnapshot;

    @Column(name = "proof_url", nullable = false, columnDefinition = "TEXT")
    private String proofUrl;

    @Column(columnDefinition = "TEXT")
    private String note;

    /**
     * Người thực chuyển — PH TỰ KHAI lúc nộp ảnh, chưa xác thực (V20260914_01).
     * Chép sang Invoice khi staff xác nhận để chi tiết hoá đơn hiện lại được.
     */
    @Embedded
    private PaymentSenderInfo sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ManualPaymentProofStatus status = ManualPaymentProofStatus.PENDING;

    @Column(name = "reject_reason", length = 255)
    private String rejectReason;

    @Column(name = "submitted_at", nullable = false)
    @Builder.Default
    private LocalDateTime submittedAt = LocalDateTime.now();

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewed_by")
    private Integer reviewedBy;
}
