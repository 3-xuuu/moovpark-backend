package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public interface CenterKeyConfigRepository extends JpaRepository<CenterKeyConfig, Integer> {

    /**
     * WHY: Dashboard list — kèm tên center, sắp xếp mới nhất trên đầu.
     * EntityGraph tránh N+1 cho center relationship.
     */
    @EntityGraph(attributePaths = {"center"})
    @Query("""
            SELECT c FROM CenterKeyConfig c
            ORDER BY c.effectiveFrom DESC
            """)
    List<CenterKeyConfig> findAllWithCenter();

    /** WHY: Check business rule — chỉ 1 active config per (centerId, passType). */
    boolean existsByCenterIdAndPassTypeAndEffectiveToIsNull(Integer centerId, int passType);

    Optional<CenterKeyConfig> findByCenterIdAndPassTypeAndEffectiveToIsNull(Integer centerId, int passType);

    /** WHY: Exclude self khi update — check duplicate cho center+passType khác id hiện tại. */
    boolean existsByCenterIdAndPassTypeAndEffectiveToIsNullAndIdNot(
            Integer centerId, int passType, Integer excludeId);

    /** WHY: Tìm active config để close khi update (close old + create new). */
    Optional<CenterKeyConfig> findByIdAndEffectiveToIsNull(Integer id);

    /** WHY: Price history — tất cả versions (cả active lẫn closed) cho 1 center + passType. */
    @Query("""
            SELECT c FROM CenterKeyConfig c
            WHERE c.centerId = :centerId AND c.passType = :passType
            ORDER BY c.effectiveFrom DESC
            """)
    List<CenterKeyConfig> findHistoryByCenterIdAndPassType(
            @Param("centerId") Integer centerId,
            @Param("passType") int passType);

    /** WHY: Active configs only — dùng cho listing/filtering. */
    List<CenterKeyConfig> findByEffectiveToIsNull();

    List<CenterKeyConfig> findByPartnerIdAndEffectiveToIsNull(Integer partnerId);

    long countByEffectiveToIsNull();

    /** Partial UPDATE i18n — xem FaqRepository.updateQuestionI18n. */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE CenterKeyConfig c SET c.marketingFeaturesI18n = :i18n WHERE c.id = :id")
    int updateMarketingFeaturesI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE CenterKeyConfig c SET c.marketingNameI18n = :i18n WHERE c.id = :id")
    int updateMarketingNameI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
