package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public interface EventRepository extends JpaRepository<Event, Integer> {
    List<Event> findByPartnerIdAndIsActiveTrueOrderByStartDateDesc(Integer partnerId);
    List<Event> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    /**
     * Aggregate events across tenant root + all sub-partners (zones).
     * Dung cho landing COMPLEX/CENTER: gom event tu cac zone con hien thi tren landing chuoi.
     *
     * @deprecated Khong loc theo {@code endDate} → event qua ngay van hien thi.
     *             Su dung {@link #findVisibleByPartnerIds(List, LocalDateTime)} cho public landing.
     *             Method giu lai cho backward compatibility, se xoa sau khi migrate xong.
     */
    @Deprecated
    List<Event> findByPartnerIdInAndIsActiveTrueOrderByStartDateDesc(List<Integer> partnerIds);

    /**
     * Public landing query — loc event con hieu luc.
     *
     * <p><b>WHY query rieng?</b><br>
     * (1) Event qua {@code endDate} → khong nen hien thi cho visitor (gay nham lan
     *     "su kien tuan truoc"). (2) Logic "expired" la business rule cua public web,
     *     khong nen leak xuong tang controller hoac client lam filter sau.</p>
     *
     * <p><b>Filter rule:</b><br>
     *   - {@code isActive = true} (admin chua tat thu cong)<br>
     *   - {@code endDate IS NULL} (ongoing event) HOAC {@code endDate >= :todayStart}<br>
     *   - {@code todayStart} = 00:00 hom nay theo timezone admin/business (caller truyen vao)</p>
     *
     * <p><b>WHY {@code >= todayStart} thay vi {@code >= now}?</b><br>
     * Khach den muon trong ngay event (event ket thuc 11h, khach den 14h) van thay
     * event tren web → click vao trang chi tiet va kiem tra duoc thong tin. Strict
     * {@code >= now} se an event ngay khi qua gio ket thuc → UX kem.</p>
     */
    @Query("""
            SELECT e FROM Event e
            WHERE e.partnerId IN :partnerIds
              AND e.isActive = true
              AND (e.endDate IS NULL OR e.endDate >= :todayStart)
            ORDER BY e.startDate DESC
            """)
    List<Event> findVisibleByPartnerIds(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("todayStart") LocalDateTime todayStart);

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

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.tagI18n = :i18n WHERE e.id = :id")
    int updateTagI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.locationI18n = :i18n WHERE e.id = :id")
    int updateLocationI18n(@Param("id") Integer id, @Param("i18n") Map<String, String> i18n);
}
