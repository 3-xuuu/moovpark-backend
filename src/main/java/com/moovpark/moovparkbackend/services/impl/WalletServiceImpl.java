package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.dto.*;

import com.moovpark.moovparkbackend.services.WalletService;

import com.moovpark.moovparkbackend.models.Wallet;
import com.moovpark.moovparkbackend.models.WalletTransaction;
import com.moovpark.moovparkbackend.repositories.WalletRepository;
import com.moovpark.moovparkbackend.repositories.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * WalletService — nghiệp vụ ví điện tử.
 *
 * Tổng hợp từ:
 *   - PartnerController.Deposit()
 *   - PartnerController.Withdraw()
 *   - PartnerController.Transfer()
 *   - PartnerController.Transactions() (pagination)
 *   - PartnerController.Statistics()
 *
 * WHY BigDecimal cho Amount:
 *   C# dùng decimal — Java equivalent là BigDecimal.
 *   Không dùng double/float vì sẽ có lỗi làm tròn (0.1 + 0.2 != 0.3).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    /**
     * Nạp tiền vào ví — tương đương PartnerController.Deposit().
     */
    @Transactional
    public Wallet deposit(Integer partnerId, BigDecimal amount,
                          String description, String referenceId) {

        Wallet wallet = getOrCreate(partnerId);
        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        recordTransaction(wallet.getId(), amount, "credit", description, referenceId);

        log.info("Deposit: partner={}, amount={}", partnerId, amount);
        return wallet;
    }

    /**
     * Rút tiền từ ví — tương đương PartnerController.Withdraw().
     *
     * Business rule: kiểm tra số dư trước khi trừ.
     */
    @Transactional
    public Wallet withdraw(Integer partnerId, BigDecimal amount,
                           String description, String referenceId) {

        Wallet wallet = getOrRequired(partnerId);

        // WHY compareTo thay vì < : BigDecimal không support operator overloading
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance.");
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        // Lưu amount âm cho debit — tương đương C# Amount = -amount
        recordTransaction(wallet.getId(), amount.negate(), "debit", description, referenceId);

        log.info("Withdraw: partner={}, amount={}", partnerId, amount);
        return wallet;
    }

    /**
     * Chuyển tiền giữa 2 ví — tương đương PartnerController.Transfer().
     *
     * Business rules:
     *  1. Sender phải đủ số dư
     *  2. Tìm recipient qua email → tạo ví nếu chưa có
     *  3. Ghi 2 transactions: debit (sender) + credit (receiver)
     */
    @Transactional
    public void transfer(Integer senderPartnerId, Integer recipientPartnerId,
                         BigDecimal amount, String description) {

        Wallet senderWallet = getOrRequired(senderPartnerId);
        if (senderWallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance.");
        }

        Wallet recipientWallet = getOrCreate(recipientPartnerId);

        senderWallet.setBalance(senderWallet.getBalance().subtract(amount));
        recipientWallet.setBalance(recipientWallet.getBalance().add(amount));

        walletRepository.save(senderWallet);
        walletRepository.save(recipientWallet);

        recordTransaction(senderWallet.getId(), amount.negate(), "debit",
                description, null);
        recordTransaction(recipientWallet.getId(), amount, "credit",
                "Received from partner " + senderPartnerId, null);

        log.info("Transfer: from={} to={} amount={}", senderPartnerId, recipientPartnerId, amount);
    }

    /**
     * Lấy lịch sử giao dịch với pagination.
     * Tương đương PartnerController.Transactions() với .Skip().Take() → Pageable.
     *
     * @param filter  "today" | "week" | "month" | "all"
     * @param type    "credit" | "debit" | ""
     * @param page    1-indexed (tương đương C#)
     * @param size    số item mỗi trang
     */
    public Page<WalletTransaction> getTransactions(Integer partnerId, String filter,
                                                    String type, int page, int size) {

        Wallet wallet = walletRepository.findByPartnerId(partnerId).orElse(null);
        if (wallet == null) {
            return Page.empty();
        }

        // WHY page-1: Spring Pageable là 0-indexed, C# là 1-indexed
        Pageable pageable = PageRequest.of(page - 1, size);
        boolean hasType = type != null && !type.isBlank();

        // Xác định khoảng thời gian theo filter
        LocalDateTime from = switch (filter.toLowerCase()) {
            case "today"  -> LocalDateTime.now().toLocalDate().atStartOfDay();
            case "week"   -> LocalDateTime.now().minusDays(7);
            case "month"  -> LocalDateTime.now().minusDays(30);
            default       -> null;
        };

        if (from != null && hasType) {
            return transactionRepository
                    .findByWalletIdAndTransactionTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                            wallet.getId(), type, from, LocalDateTime.now(), pageable);
        } else if (from != null) {
            return transactionRepository
                    .findByWalletIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                            wallet.getId(), from, LocalDateTime.now(), pageable);
        } else if (hasType) {
            return transactionRepository
                    .findByWalletIdAndTransactionTypeOrderByTransactionDateDesc(
                            wallet.getId(), type, pageable);
        } else {
            return transactionRepository
                    .findByWalletIdOrderByTransactionDateDesc(wallet.getId(), pageable);
        }
    }

    /**
     * Thống kê ví — tương đương PartnerController.Statistics().
     */
    public Map<String, Object> getStatistics(Integer partnerId) {
        Wallet wallet = walletRepository.findByPartnerId(partnerId).orElse(null);
        Map<String, Object> stats = new HashMap<>();

        if (wallet == null) {
            stats.put("totalIncome",           BigDecimal.ZERO);
            stats.put("totalExpense",          BigDecimal.ZERO);
            stats.put("thisMonthTransactions", 0L);
            stats.put("pendingTransactions",   0);
            return stats;
        }

        BigDecimal income  = transactionRepository.sumAmountByWalletIdAndType(wallet.getId(), "credit");
        BigDecimal expense = transactionRepository.sumAmountByWalletIdAndType(wallet.getId(), "debit")
                             .abs(); // Expense luôn dương khi hiển thị

        long thisMonth = transactionRepository.countRecentTransactions(
                wallet.getId(), LocalDateTime.now().minusDays(30));

        stats.put("totalIncome",           income);
        stats.put("totalExpense",          expense);
        stats.put("thisMonthTransactions", thisMonth);
        stats.put("pendingTransactions",   0); // Placeholder — giống C#
        return stats;
    }

    // ──────────────────── Private Helpers ────────────────────

    /**
     * Lấy Wallet theo partnerId, tạo mới nếu chưa có — "upsert" pattern.
     * Tương đương C# pattern: "if (wallet == null) { wallet = new Wallet {...}; _context.Add(wallet); }"
     */
    @Transactional
    public Wallet getOrCreate(Integer partnerId) {
        return walletRepository.findByPartnerId(partnerId)
                .orElseGet(() -> walletRepository.save(
                        Wallet.builder()
                                .partnerId(partnerId)
                                .balance(BigDecimal.ZERO)
                                .passPoint(BigDecimal.ZERO)
                                .createdAt(LocalDateTime.now())
                                .currency("VND")
                                .build()
                ));
    }

    private Wallet getOrRequired(Integer partnerId) {
        return walletRepository.findByPartnerId(partnerId)
                .orElseThrow(() -> new RuntimeException("Wallet not found."));
    }

    private void recordTransaction(Integer walletId, BigDecimal amount,
                                   String type, String description, String referenceId) {
        WalletTransaction tx = WalletTransaction.builder()
                .walletId(walletId)
                .amount(amount)
                .transactionType(type)
                .description(description)
                .referenceId(referenceId)
                .transactionDate(LocalDateTime.now())
                .build();
        transactionRepository.save(tx);
    }
}
