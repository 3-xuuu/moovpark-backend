package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Lịch sử giao dịch của Wallet. */
@Entity
@Table(name = "wallet_transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    // WHY: DECIMAL(18,2) — chuẩn tài chính; không dùng float/double
    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    // "CREDIT" hoặc "DEBIT"
    @Column(name = "transaction_type")
    private String transactionType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "transaction_date")
    private LocalDateTime transactionDate;

    @Column(name = "reference_id")
    private String referenceId;

    @Column(name = "is_pass_point")
    private Boolean isPassPoint;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", insertable = false, updatable = false)
    private Wallet wallet;

}
