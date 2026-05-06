package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface EventRepository extends JpaRepository<Event, Integer> {
    List<Event> findByPartnerIdAndIsActiveTrueOrderByStartDateDesc(Integer partnerId);
    List<Event> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    /**
     * Aggregate events across tenant root + all sub-partners (zones).
     * Dung cho landing COMPLEX/CENTER: gom event tu cac zone con hien thi tren landing chuoi.
     */
    List<Event> findByPartnerIdInAndIsActiveTrueOrderByStartDateDesc(List<Integer> partnerIds);

    /**
     * Admin COMPLEX/CENTER: gom toan bo events (active + inactive) cua self + children.
     * Dung cho /api/events admin endpoint khi root quan ly events cua tat ca zone con.
     */
    List<Event> findByPartnerIdInOrderByCreatedAtDesc(List<Integer> partnerIds);

    /**
     * Partial UPDATE i18n cot — concurrent-safe khi listener chay 2 thread fan-out
     * cho title + description song song. Tranh load-modify-save full entity (race
     * condition gay null cho field con lai).
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.titleI18n = :i18n WHERE e.id = :id")
    int updateTitleI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.descriptionI18n = :i18n WHERE e.id = :id")
    int updateDescriptionI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.ctaTextI18n = :i18n WHERE e.id = :id")
    int updateCtaTextI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
