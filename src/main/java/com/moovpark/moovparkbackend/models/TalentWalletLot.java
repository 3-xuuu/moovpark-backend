package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Một lô Credits của ví Talent (V176): mỗi lần nạp một lô, hạn 12 tháng kể từ ngày mua. Đơn vị là đơn vị nhỏ nhất của loại tiền
 * của ví (VND đồng, USD cent) như {@link TalentWallet#getBalance()}. Chỉ {@code TalentWalletService} được đổi
 * {@link #remainingMinor}, luôn dưới khoá dòng ví.
 */
@Entity
@Table(name = "talent_wallet_lots")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentWalletLot extends BaseEntity {

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    /** Dòng sổ TOPUP sinh ra lô này; null = lô backfill hoặc lô nhận tiền hoàn mà lô gốc đã hết hạn. */
    @Column(name = "source_ledger_id")
    private Integer sourceLedgerId;

    @Column(name = "credits_minor_initial", nullable = false)
    private long initialMinor;

    @Column(name = "remaining_minor", nullable = false)
    private long remainingMinor;

    @Column(name = "purchased_at", nullable = false)
    private LocalDateTime purchasedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
