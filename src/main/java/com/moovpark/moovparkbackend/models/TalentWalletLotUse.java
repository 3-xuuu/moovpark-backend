package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

/**
 * Một khoản trừ lấy bao nhiêu từ lô nào (V176), để hoàn tiền (FEE_REVERSAL) trả đúng về lô gốc. Bảng
 * không cần audit, chỉ ghi thêm.
 */
@Entity
@Table(name = "talent_wallet_lot_uses")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentWalletLotUse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "ledger_id", nullable = false)
    private Integer ledgerId;

    @Column(name = "lot_id", nullable = false)
    private Integer lotId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;
}
