package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.EventRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Integer> {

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
}
