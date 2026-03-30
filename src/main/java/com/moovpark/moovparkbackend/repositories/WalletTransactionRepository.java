package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.WalletTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository WalletTransaction — hỗ trợ filter + pagination cho màn hình Transactions.
 *
 * WHY Pageable: .Skip().Take() của LINQ → Spring Data Page<T> để không load toàn bộ bảng vào memory.
 */
@Repository
public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Integer> {

    // LINQ: WalletTransactions.Where(t => t.WalletId == walletId) với pagination
    Page<WalletTransaction> findByWalletIdOrderByTransactionDateDesc(Integer walletId, Pageable pageable);

    // LINQ: WalletTransactions.Where(t => t.WalletId == walletId && t.TransactionType == type)
    Page<WalletTransaction> findByWalletIdAndTransactionTypeOrderByTransactionDateDesc(
            Integer walletId, String transactionType, Pageable pageable);

    // LINQ: ...Where(t => t.TransactionDate >= from && t.TransactionDate <= to)
    Page<WalletTransaction> findByWalletIdAndTransactionDateBetweenOrderByTransactionDateDesc(
            Integer walletId, LocalDateTime from, LocalDateTime to, Pageable pageable);

    // LINQ: ...Where(t => t.TransactionType == type && t.TransactionDate >= from)
    Page<WalletTransaction> findByWalletIdAndTransactionTypeAndTransactionDateBetweenOrderByTransactionDateDesc(
            Integer walletId, String transactionType, LocalDateTime from, LocalDateTime to, Pageable pageable);

    // LINQ: SumAsync(t => t.Amount) Where type == "credit"
    @Query("""
            SELECT COALESCE(SUM(t.amount), 0) FROM WalletTransaction t
            WHERE t.walletId = :walletId AND t.transactionType = :type
            """)
    BigDecimal sumAmountByWalletIdAndType(
            @Param("walletId") Integer walletId,
            @Param("type") String type
    );

    // LINQ: CountAsync() Where transactionDate >= from
    @Query("""
            SELECT COUNT(t) FROM WalletTransaction t
            WHERE t.walletId = :walletId AND t.transactionDate >= :from
            """)
    long countRecentTransactions(
            @Param("walletId") Integer walletId,
            @Param("from") LocalDateTime from
    );
}
