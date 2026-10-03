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
}
