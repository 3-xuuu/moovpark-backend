package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Một dòng trừ điểm đã lấy bao nhiêu điểm từ lô thưởng nào (V24). Huỷ đơn trả điểm thưởng về đúng lô
 * cũ, giữ hạn cũ — không sinh lô mới hạn mới.
 */
@Entity
@Table(name = "point_ledger_lot_use")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointLedgerLotUse extends BaseEntity {

    @Column(name = "ledger_id", nullable = false)
    private Integer ledgerId;

    @Column(name = "lot_id", nullable = false)
    private Integer lotId;

    @Column(name = "points", nullable = false)
    private int points;
}
