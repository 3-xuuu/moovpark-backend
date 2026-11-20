package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentWalletLedgerEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TalentWalletLedgerRepository extends JpaRepository<TalentWalletLedgerEntry, Integer> {

    Optional<TalentWalletLedgerEntry> findByIdempotencyKey(String idempotencyKey);

    /** Báo cáo admin: [walletId, entryType, tổng amount (có dấu), số dòng] trong [from, to). */
    @Query("""
            SELECT l.walletId, l.entryType, SUM(l.amount), COUNT(l) FROM TalentWalletLedgerEntry l
            WHERE l.createdAt >= :from AND l.createdAt < :to
            GROUP BY l.walletId, l.entryType
            """)
    List<Object[]> sumByWalletAndType(@Param("from") java.time.LocalDateTime from, @Param("to") java.time.LocalDateTime to);

    boolean existsByInvoiceId(Integer invoiceId);

    boolean existsByIdempotencyKey(String idempotencyKey);

    /** Sổ phân trang cho nhà tuyển dụng, mới nhất trước. */
    org.springframework.data.domain.Page<TalentWalletLedgerEntry> findByWalletIdOrderByIdDesc(Integer walletId, Pageable page);

    /** Trang đầu của sổ, mới nhất trước. */
    @Query("SELECT e FROM TalentWalletLedgerEntry e WHERE e.walletId = :walletId ORDER BY e.id DESC")
    List<TalentWalletLedgerEntry> firstPage(@Param("walletId") Integer walletId, Pageable page);

    /** Trang kế theo con trỏ {@code id} của dòng cuối trang trước. */
    @Query("SELECT e FROM TalentWalletLedgerEntry e WHERE e.walletId = :walletId AND e.id < :beforeId ORDER BY e.id DESC")
    List<TalentWalletLedgerEntry> pageBefore(@Param("walletId") Integer walletId, @Param("beforeId") Integer beforeId,
                                             Pageable page);
}
