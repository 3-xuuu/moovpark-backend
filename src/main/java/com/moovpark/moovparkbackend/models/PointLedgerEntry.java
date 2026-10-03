package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Một dòng sổ điểm — chỉ ghi thêm, không sửa (V22, docs/WALLET_POINTS_PLAN.md §3.3 luật 4).
 *
 * <p>Mỗi thay đổi số dư ví là đúng một dòng, ghi cả phần thay đổi lẫn số dư SAU giao dịch, nên đọc
 * sổ là dựng lại được lịch sử ví mà không cần cộng dồn. Sửa sai bằng dòng đảo. {@link #refId} đổi
 * nghĩa theo {@link #entryType} (xem {@link PointLedgerEntryType}).</p>
 */
@Entity
@Table(name = "point_ledger")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointLedgerEntry extends BaseEntity {

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private PointLedgerEntryType entryType;

    @Column(name = "paid_delta", nullable = false)
    private int paidDelta;

    @Column(name = "bonus_delta", nullable = false)
    private int bonusDelta;

    @Column(name = "paid_after", nullable = false)
    private int paidAfter;

    @Column(name = "bonus_after", nullable = false)
    private int bonusAfter;

    @Column(name = "ref_id")
    private Integer refId;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    /** Cùng khoá gọi lại thì trả về dòng cũ, không ghi lần hai (UNIQUE ở DB). */
    @Column(name = "idempotency_key", length = 80)
    private String idempotencyKey;

    @Column(name = "note", length = 500)
    private String note;
}
