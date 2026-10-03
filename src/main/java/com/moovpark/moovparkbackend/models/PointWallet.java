package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Ví điểm: một người ở một tổ hợp (V21, docs/WALLET_POINTS_PLAN.md §3.1).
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
}
