package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointBonusLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointBonusLotRepository extends JpaRepository<PointBonusLot, Integer> {

    /** Lô còn điểm, hết hạn sớm nhất trước — đúng thứ tự trừ của luật 9. */
    List<PointBonusLot> findByWalletIdAndRemainingPointsGreaterThanOrderByExpiresAtAscIdAsc(
            Integer walletId, int remainingPoints);

    /** Lô thưởng sinh ra từ một dòng sổ (vd lần nạp kèm thưởng) — huỷ lần nạp nhầm thu lại lô này. */
    java.util.Optional<PointBonusLot> findFirstByLedgerId(Integer ledgerId);

    /** Ví còn lô thưởng quá hạn chưa trừ — job hết hạn hằng đêm. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT DISTINCT l.walletId FROM PointBonusLot l
            WHERE l.remainingPoints > 0 AND l.expiresAt <= :now
            """)
    List<Integer> findWalletIdsWithExpiredLots(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    /** Điểm thưởng còn hiệu lực của một tổ hợp sẽ hết hạn trước {@code until} (báo cáo W4). */
    @org.springframework.data.jpa.repository.Query("""
            SELECT COALESCE(SUM(l.remainingPoints), 0) FROM PointBonusLot l, PointWallet w
            WHERE w.id = l.walletId AND w.rootPartnerId = :rootId
              AND l.remainingPoints > 0 AND l.expiresAt > :now AND l.expiresAt <= :until
            """)
    long sumExpiringBetween(@org.springframework.data.repository.query.Param("rootId") Integer rootId,
                            @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                            @org.springframework.data.repository.query.Param("until") java.time.LocalDateTime until);

    /** Lô còn hạn và còn điểm, hết hạn sớm nhất trước — app hiện "sắp hết hạn". */
    @org.springframework.data.jpa.repository.Query("""
            SELECT l FROM PointBonusLot l
            WHERE l.walletId = :walletId AND l.remainingPoints > 0 AND l.expiresAt > :now
            ORDER BY l.expiresAt ASC, l.id ASC
            """)
    List<PointBonusLot> findLiveLots(@org.springframework.data.repository.query.Param("walletId") Integer walletId,
                                     @org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);

    /** Lô còn điểm sẽ hết hạn trong (now, until] mà chưa báo — job báo trước hạn. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT l FROM PointBonusLot l
            WHERE l.remainingPoints > 0 AND l.expiryWarnedAt IS NULL
              AND l.expiresAt > :now AND l.expiresAt <= :until
            ORDER BY l.walletId ASC, l.expiresAt ASC
            """)
    List<PointBonusLot> findLotsToWarn(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,
                                       @org.springframework.data.repository.query.Param("until") java.time.LocalDateTime until);
}
