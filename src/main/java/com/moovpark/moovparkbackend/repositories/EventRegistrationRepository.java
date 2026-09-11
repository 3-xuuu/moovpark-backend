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

    /** Ke toan: yeu cau xuat VAT chua xu ly, gom ca cay (root + branch). */
    List<EventRegistration> findByPartnerIdInAndInvoiceRequestedTrueOrderByCreatedAtDesc(List<Integer> partnerIds);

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
                   (:phoneHash <> '' AND r.customerPhoneHash = :phoneHash) OR
                   (:phoneTail <> '' AND r.customerPhoneTail LIKE CONCAT('%', :phoneTail)) OR
                   (:emailHash <> '' AND r.customerEmailHash = :emailHash))
            ORDER BY r.createdAt DESC
            """)
    Page<EventRegistration> pageByPartnerScope(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("status") String status,
            @Param("search") String search,
            @Param("phoneHash") String phoneHash,
            @Param("phoneTail") String phoneTail,
            @Param("emailHash") String emailHash,
            Pageable pageable);

    /**
     * [WEB ADMIN] Event check-in history paginated — chỉ load registration ĐÃ
     * có check-in (`checkedInAt IS NOT NULL`), phục vụ trang scan-history tab 2.
     *
     * <p>WHY filter checkedInAt thay vì status: 1 registration có thể CONFIRMED
     * nhưng chưa check-in (khách chưa đến). Trang history chỉ quan tâm
     * "đã quét QR thực sự" → check theo timestamp.</p>
     *
     * <p>WHY hierarchy 1 tầng (cha → con trực tiếp): theo design Staff/Gate
     * Scanner gắn vào leaf Partner. COMPLEX/CENTER chỉ aggregate view.</p>
     */
    @Query(value = """
            SELECT r FROM EventRegistration r
            LEFT JOIN FETCH r.event
            WHERE (r.partnerId = :partnerId
                   OR r.partnerId IN (SELECT p.id FROM com.moovpark.moovparkbackend.models.Partner p WHERE p.parentId = :partnerId))
              AND r.checkedInAt IS NOT NULL
              AND r.checkedInAt BETWEEN :from AND :to
            ORDER BY r.checkedInAt DESC
            """,
            countQuery = """
            SELECT COUNT(r) FROM EventRegistration r
            WHERE (r.partnerId = :partnerId
                   OR r.partnerId IN (SELECT p.id FROM com.moovpark.moovparkbackend.models.Partner p WHERE p.parentId = :partnerId))
              AND r.checkedInAt IS NOT NULL
              AND r.checkedInAt BETWEEN :from AND :to
            """)
    Page<EventRegistration> findCheckInHistory(
            @Param("partnerId") Integer partnerId,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to,
            Pageable pageable);

    /**
     * Revenue aggregation — CONFIRMED registrations co amount > 0 trong window.
     *
     * WHY filter amount IS NOT NULL:
     *   → Event mien phi (price NULL hoac 0) van co registration CONFIRMED nhung
     *     KHONG dong gop revenue. Filter NULL tai DB cheaper hon load roi filter
     *     o memory (assume mass free events o thi truong VN).
     *
     * WHY confirmed_at thay vi created_at:
     *   → Revenue recognition timeline. Reg PENDING tu thang truoc confirm thang
     *     nay → revenue thuoc thang confirm.
     */
    @Query("""
            SELECT r FROM EventRegistration r
            WHERE r.partnerId IN :partnerIds
              AND r.status = 'CONFIRMED'
              AND r.amount IS NOT NULL
              AND r.confirmedAt IS NOT NULL
              AND r.confirmedAt BETWEEN :from AND :to
            """)
    List<EventRegistration> findConfirmedRevenueInRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") java.time.LocalDateTime from,
            @Param("to") java.time.LocalDateTime to);
}
