package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.EventRegistration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Integer> {

    /**
     * Tra cuu nhanh khi scan QR / mo public ticket page.
     * WHY: ticketCode co unique index (filtered IS NOT NULL) → query O(1).
     */
    Optional<EventRegistration> findByTicketCode(String ticketCode);

    /** Admin check-in dashboard: load tat ca CONFIRMED registration cua 1 event. */
    List<EventRegistration> findByEventIdAndStatusOrderByCheckedInAtDesc(Integer eventId, String status);


    /** Admin: tat ca registrations cua partner, sap xep moi nhat truoc. */
    List<EventRegistration> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    /** Admin: filter theo status (vd "tat ca PENDING can xu ly"). */
    List<EventRegistration> findByPartnerIdAndStatusOrderByCreatedAtDesc(Integer partnerId, String status);

    /**
     * Admin COMPLEX/CENTER: gom registrations cua chinh no + cac zone/branch con.
     * WHY: Event sinh ra o sub-partner → registration.partnerId = sub-partnerId.
     *      Chuoi (root) phai thay het de confirm.
     */
    List<EventRegistration> findByPartnerIdInOrderByCreatedAtDesc(List<Integer> partnerIds);

    /** Variant co filter status cho 1 tap partner. */
    List<EventRegistration> findByPartnerIdInAndStatusOrderByCreatedAtDesc(List<Integer> partnerIds, String status);

    /** Admin: registrations cua 1 event cu the. */
    List<EventRegistration> findByEventIdOrderByCreatedAtDesc(Integer eventId);

    /** Count CONFIRMED registrations de double-check Event.currentBookings (data integrity). */
    long countByEventIdAndStatus(Integer eventId, String status);

    /**
     * Paginated query — search vao customerName/Phone/Email, optional status filter.
     * WHY: ORDER BY createdAt DESC (moi nhat truoc) — admin xu ly registration moi truoc.
     * WHY KHONG dung 2-query pattern nhu Student?
     *   → EventRegistration KHONG co lazy collection JOIN FETCH → khong multiplication issue.
     *     Single query Page<Entity> → simpler.
     */
    @Query("""
            SELECT r FROM EventRegistration r
            WHERE r.partnerId IN :partnerIds
              AND (:status = '' OR r.status = :status)
              AND (:search = '' OR
                   LOWER(r.customerName)  LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(r.customerPhone) LIKE LOWER(CONCAT('%', :search, '%')) OR
                   LOWER(r.customerEmail) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY r.createdAt DESC
            """)
    Page<EventRegistration> pageByPartnerScope(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("status") String status,
            @Param("search") String search,
            Pageable pageable);
}
