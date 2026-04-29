package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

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
}
