package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Ví điểm: một người ở một tổ hợp (V22, docs/WALLET_POINTS_PLAN.md §3.1).
 *
 * <p>Hai số dư tách riêng: điểm nạp mang giá trị tiền, điểm thưởng giá trị doanh thu bằng 0 và có
 * hạn theo lô ({@link PointBonusLot}). Chỉ {@code PointWalletServiceImpl} được đổi số dư — luôn khoá
 * dòng ví trước, và luôn ghi kèm một dòng {@link PointLedgerEntry}.</p>
 */
@Entity
@Table(name = "point_wallets")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointWallet extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 10)
    private PointWalletOwnerType ownerType;

    /** {@code parents.id} hoặc {@code teachers.id} theo {@link #ownerType}. */
    @Column(name = "owner_id", nullable = false)
    private Integer ownerId;

    @Column(name = "paid_balance", nullable = false)
    private int paidBalance;

    @Column(name = "bonus_balance", nullable = false)
    private int bonusBalance;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private PointWalletStatus status;

    @Column(name = "lock_reason", length = 300)
    private String lockReason;

    @Column(name = "locked_at")
    private java.time.LocalDateTime lockedAt;

    @Column(name = "locked_by_user_id")
    private Integer lockedByUserId;

    /** BCrypt của PIN trả điểm (V24). {@code null} = chưa đặt PIN. */
    @Column(name = "pin_hash", length = 100)
    private String pinHash;

    /** Số lần sai PIN liên tiếp; về 0 khi nhập đúng. */
    @Column(name = "pin_failed_attempts", nullable = false)
    private int pinFailedAttempts;

    /** Sai PIN quá nhiều lần: không nhận PIN tới lúc này. */
    @Column(name = "pin_locked_until")
    private java.time.LocalDateTime pinLockedUntil;
}
