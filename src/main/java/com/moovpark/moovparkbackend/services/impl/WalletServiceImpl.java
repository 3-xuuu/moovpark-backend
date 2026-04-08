package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.WalletResponses.*;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Wallet;
import com.moovpark.moovparkbackend.models.WalletTransaction;
import com.moovpark.moovparkbackend.repositories.WalletRepository;
import com.moovpark.moovparkbackend.repositories.WalletTransactionRepository;
import com.moovpark.moovparkbackend.services.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * WalletService — nghiệp vụ ví điện tử.
 * WHY BigDecimal: C# dùng decimal — Java equivalent là BigDecimal.
 * Không dùng double/float vì lỗi làm tròn (0.1 + 0.2 != 0.3).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WalletServiceImpl implements WalletService {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository transactionRepository;

    @Override
    @Transactional
    public WalletSummary getOrCreate(Integer partnerId) {
        return toSummary(findOrCreateWallet(partnerId));
    }

    @Override
    @Transactional
    public WalletSummary deposit(Integer partnerId, BigDecimal amount,
                                 String description, String referenceId) {
        Wallet wallet = findOrCreateWallet(partnerId);
        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        recordTransaction(wallet.getId(), amount, "credit", description, referenceId);
        log.info("Deposit: partner={}, amount={}", partnerId, amount);
        return toSummary(wallet);
    }

    @Override
    @Transactional
    public WalletSummary withdraw(Integer partnerId, BigDecimal amount,
                                  String description, String referenceId) {
        Wallet wallet = findOrThrow(partnerId);
        validateSufficientBalance(wallet, amount);

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        recordTransaction(wallet.getId(), amount.negate(), "debit", description, referenceId);
        log.info("Withdraw: partner={}, amount={}", partnerId, amount);
        return toSummary(wallet);
    }

    @Override
    @Transactional
    public void transfer(Integer senderPartnerId, Integer recipientPartnerId,
                         BigDecimal amount, String description) {
        Wallet senderWallet = findOrThrow(senderPartnerId);
        validateSufficientBalance(senderWallet, amount);

        Wallet recipientWallet = findOrCreateWallet(recipientPartnerId);

        senderWallet.setBalance(senderWallet.getBalance().subtract(amount));
        recipientWallet.setBalance(recipientWallet.getBalance().add(amount));
        walletRepository.save(senderWallet);
        walletRepository.save(recipientWallet);

        recordTransaction(senderWallet.getId(), amount.negate(), "debit", description, null);
        recordTransaction(recipientWallet.getId(), amount, "credit",
                "Received from partner " + senderPartnerId, null);
        log.info("Transfer: from={} to={} amount={}", senderPartnerId, recipientPartnerId, amount);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionSummary> getTransactions(Integer partnerId, String filter,
                                                     String type, int page, int size) {
        Wallet wallet = walletRepository.findByPartnerId(partnerId).orElse(null);
        if (wallet == null) return Page.empty();

        Pageable pageable = PageRequest.of(page - 1, size);
        boolean hasType = type != null && !type.isBlank();
        LocalDateTime from = resolveFilterDate(filter);

        Page<WalletTransaction> txPage = queryTransactions(wallet.getId(), from, hasType ? type : null, pageable);
        return txPage.map(this::toTransactionSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public WalletStatistics getStatistics(Integer partnerId) {
        Wallet wallet = walletRepository.findByPartnerId(partnerId).orElse(null);
        if (wallet == null) {
            return new WalletStatistics(BigDecimal.ZERO, BigDecimal.ZERO, 0L, 0);
        }

        BigDecimal income = transactionRepository.sumAmountByWalletIdAndType(wallet.getId(), "credit");
        BigDecimal expense = transactionRepository.sumAmountByWalletIdAndType(wallet.getId(), "debit").abs();
        long thisMonth = transactionRepository.countRecentTransactions(
                wallet.getId(), LocalDateTime.now().minusDays(30));

        return new WalletStatistics(income, expense, thisMonth, 0);
    }

    // ──────────────────── Private Helpers ────────────────────

    private Wallet findOrCreateWallet(Integer partnerId) {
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

    private Wallet findOrThrow(Integer partnerId) {
        return walletRepository.findByPartnerId(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for partner: " + partnerId));
    }

    private void validateSufficientBalance(Wallet wallet, BigDecimal amount) {
        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance.");
        }
    }

    private LocalDateTime resolveFilterDate(String filter) {
        return switch (filter != null ? filter.toLowerCase() : "all") {
            case "today" -> LocalDateTime.now().toLocalDate().atStartOfDay();
            case "week"  -> LocalDateTime.now().minusDays(7);
            case "month" -> LocalDateTime.now().minusDays(30);
            default      -> null;
        };
    }

    private Page<WalletTransaction> queryTransactions(Integer walletId, LocalDateTime from,
                                                       String type, Pageable pageable) {
        if (from != null && type != null) {
            return transactionRepository
                    .findByWalletIdAndTransactionTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
                            walletId, type, from, LocalDateTime.now(), pageable);
        } else if (from != null) {
            return transactionRepository
                    .findByWalletIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                            walletId, from, LocalDateTime.now(), pageable);
        } else if (type != null) {
            return transactionRepository
                    .findByWalletIdAndTransactionTypeOrderByTransactionDateDesc(
                            walletId, type, pageable);
        } else {
            return transactionRepository
                    .findByWalletIdOrderByTransactionDateDesc(walletId, pageable);
        }
    }

    private void recordTransaction(Integer walletId, BigDecimal amount,
                                   String type, String description, String referenceId) {
        transactionRepository.save(WalletTransaction.builder()
                .walletId(walletId)
                .amount(amount)
                .transactionType(type)
                .description(description)
                .referenceId(referenceId)
                .transactionDate(LocalDateTime.now())
                .build());
    }

    private WalletSummary toSummary(Wallet w) {
        return new WalletSummary(w.getId(), w.getPartnerId(), w.getBalance(),
                w.getPassPoint(), w.getCurrency(), w.getCreatedAt());
    }

    private TransactionSummary toTransactionSummary(WalletTransaction tx) {
        return new TransactionSummary(tx.getId(), tx.getAmount(), tx.getTransactionType(),
                tx.getDescription(), tx.getReferenceId(), tx.getTransactionDate());
    }
}
