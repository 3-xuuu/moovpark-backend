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

    /** Bản dịch tự động của tên (TranslationListener, §7.16). */
    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true)
    @org.springframework.data.jpa.repository.Query("UPDATE PointTopupCampaign x SET x.nameI18n = :i18n WHERE x.id = :id")
    int updateNameI18n(@org.springframework.data.repository.query.Param("id") Integer id,
               @org.springframework.data.repository.query.Param("i18n") java.util.Map<String, String> i18n);
}
