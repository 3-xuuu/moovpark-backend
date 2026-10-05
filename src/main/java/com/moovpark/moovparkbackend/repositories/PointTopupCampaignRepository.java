package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointTopupCampaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface PointTopupCampaignRepository extends JpaRepository<PointTopupCampaign, Integer> {

    List<PointTopupCampaign> findByRootPartnerIdOrderByStartsAtDescIdDesc(Integer rootPartnerId);

    /** Chiến dịch đang chạy lúc {@code at}. */
    @Query("SELECT c FROM PointTopupCampaign c WHERE c.rootPartnerId = :rootId AND c.enabled = true "
            + "AND c.startsAt <= :at AND c.endsAt > :at")
    List<PointTopupCampaign> findActive(@Param("rootId") Integer rootId, @Param("at") LocalDateTime at);
}
