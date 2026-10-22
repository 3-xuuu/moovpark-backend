package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TalentWalletEntryType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Một dòng sổ ví phí Talent — chỉ ghi thêm, không sửa (V95). Ghi cả phần thay đổi lẫn số dư SAU giao dịch; sửa sai bằng dòng
 * đảo. {@link #idempotencyKey} UNIQUE: cùng một thao tác gọi lại (webhook về hai lần, job chạy chồng) không ghi hai dòng.
 */
@Entity
@Table(name = "talent_wallet_ledger")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentWalletLedgerEntry extends BaseEntity {

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 20)
    private TalentWalletEntryType entryType;

    /** Có dấu: TOPUP / FEE_REVERSAL dương, FEE âm. */
    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "balance_after", nullable = false)
    private long balanceAfter;

    @Column(name = "invoice_id")
    private Integer invoiceId;

    @Column(name = "schedule_id")
    private Integer scheduleId;

    @Column(name = "placement_id")
    private Integer placementId;

    /** Điều khoản không hoàn tiền khách đã đồng ý lúc nạp. */
    @Column(name = "terms_version", length = 40)
    private String termsVersion;

    @Column(name = "idempotency_key", nullable = false, length = 80)
    private String idempotencyKey;
}
