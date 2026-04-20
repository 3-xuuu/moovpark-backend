package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response DTOs cho Wallet module.
 * WHY: Không leak raw Wallet entity ra controller — chỉ expose cần thiết.
 */
public class WalletResponses {

    public record WalletSummary(
            Integer id,
            Integer partnerId,
            Integer parentId,
            Integer studentId,
            Integer teacherId,
            BigDecimal balance,
            BigDecimal passPoint,
            String currency,
            LocalDateTime createdAt
    ) {}

    public record TransactionSummary(
            Integer id,
            Integer walletId,
            BigDecimal amount,
            String transactionType,
            String description,
            String referenceId,
            boolean isPassPoint,
            LocalDateTime transactionDate
    ) {}

    public record WalletStatistics(
            BigDecimal totalIncome,
            BigDecimal totalExpense,
            long thisMonthTransactions,
            int pendingTransactions
    ) {}
}
