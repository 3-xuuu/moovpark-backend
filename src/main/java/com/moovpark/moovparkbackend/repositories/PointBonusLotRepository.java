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

    /** Ví còn lô thưởng quá hạn chưa trừ — job hết hạn hằng đêm. */
    @org.springframework.data.jpa.repository.Query("""
            SELECT DISTINCT l.walletId FROM PointBonusLot l
            WHERE l.remainingPoints > 0 AND l.expiresAt <= :now
            """)
    List<Integer> findWalletIdsWithExpiredLots(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now);
}
