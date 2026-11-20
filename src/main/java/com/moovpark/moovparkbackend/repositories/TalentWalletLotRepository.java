package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentWalletLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface TalentWalletLotRepository extends JpaRepository<TalentWalletLot, Integer> {

    /** Lô còn dư của ví, lô sắp hết hạn trước (thứ tự trừ FIFO). */
    @Query("""
            SELECT l FROM TalentWalletLot l
            WHERE l.walletId = :walletId AND l.remainingMinor > 0
            ORDER BY l.expiresAt ASC, l.id ASC
            """)
    List<TalentWalletLot> findOpenFifo(@Param("walletId") Integer walletId);

    /** Lô còn dư đã quá hạn tại {@code now}. */
    @Query("""
            SELECT l FROM TalentWalletLot l
            WHERE l.walletId = :walletId AND l.remainingMinor > 0 AND l.expiresAt <= :now
            ORDER BY l.expiresAt ASC, l.id ASC
            """)
    List<TalentWalletLot> findDue(@Param("walletId") Integer walletId, @Param("now") LocalDateTime now);

    /** Ví có ít nhất một lô còn dư đã quá hạn — job hằng ngày. */
    @Query("SELECT DISTINCT l.walletId FROM TalentWalletLot l WHERE l.remainingMinor > 0 AND l.expiresAt <= :now")
    List<Integer> findWalletIdsWithDueLots(@Param("now") LocalDateTime now);

    @Query("SELECT COALESCE(SUM(l.remainingMinor), 0) FROM TalentWalletLot l WHERE l.walletId = :walletId")
    long sumRemaining(@Param("walletId") Integer walletId);

    /** Lô còn dư hết hạn trong (now, until] — hiện "sắp hết hạn" cho nhà tuyển dụng. */
    @Query("""
            SELECT l FROM TalentWalletLot l
            WHERE l.walletId = :walletId AND l.remainingMinor > 0 AND l.expiresAt > :now AND l.expiresAt <= :until
            ORDER BY l.expiresAt ASC, l.id ASC
            """)
    List<TalentWalletLot> findExpiringBetween(@Param("walletId") Integer walletId, @Param("now") LocalDateTime now,
                                              @Param("until") LocalDateTime until);

    Optional<TalentWalletLot> findBySourceLedgerId(Integer sourceLedgerId);

    /** Hạn của các lô sinh từ những dòng nạp này — cột "hết hạn" ở sổ. */
    List<TalentWalletLot> findBySourceLedgerIdIn(Collection<Integer> sourceLedgerIds);
}
