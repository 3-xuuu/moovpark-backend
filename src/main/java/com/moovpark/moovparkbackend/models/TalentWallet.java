package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Ví phí Talent của một trung tâm gốc (V95). Số dư là tiền thật, đơn vị nhỏ nhất của {@link #currencyCode}
 * (VND đồng, USD cent) và CÓ THỂ ÂM: buổi đã dạy thì phí vẫn phát sinh dù ví hết. Chỉ {@code TalentWalletService} được đổi
 * số dư — luôn khoá dòng ví trước, luôn ghi kèm một {@link TalentWalletLedgerEntry}.
 */
@Entity
@Table(name = "talent_wallets")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentWallet extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "balance", nullable = false)
    private long balance;

    /** Đã nhắc "sắp hết" trong đợt thấp hiện tại; xoá khi số dư lên lại trên ngưỡng. */
    @Column(name = "low_balance_notified_at")
    private LocalDateTime lowBalanceNotifiedAt;
}
