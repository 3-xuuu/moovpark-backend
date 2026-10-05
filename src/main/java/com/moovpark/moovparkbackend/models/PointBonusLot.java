package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Một lô điểm thưởng có hạn riêng (V22, docs/WALLET_POINTS_PLAN.md §4.3).
 *
 * <p>Tổng {@link #remainingPoints} của các lô còn hạn luôn bằng {@code PointWallet.bonusBalance} sau
 * mỗi lần ghi ví: lô quá hạn bị trừ khỏi ví ở lần chạm ví kế tiếp, trước mọi thao tác khác.</p>
 */
@Entity
@Table(name = "point_bonus_lots")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointBonusLot extends BaseEntity {

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    /** Dòng sổ đã cộng lô này. */
    @Column(name = "ledger_id", nullable = false)
    private Integer ledgerId;

    @Column(name = "granted_points", nullable = false)
    private int grantedPoints;

    @Column(name = "remaining_points", nullable = false)
    private int remainingPoints;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    /** Đã báo chủ ví "sắp hết hạn" (V27); null = chưa báo. */
    @Column(name = "expiry_warned_at")
    private LocalDateTime expiryWarnedAt;
}
