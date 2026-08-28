package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Integer> {

    List<Invoice> findByPartnerId(Integer partnerId);

    List<Invoice> findByRegistrationRequestId(Integer registrationRequestId);

    Optional<Invoice> findByGuestOrderId(Integer guestOrderId);

    Optional<Invoice> findByEventRegistrationId(Integer eventRegistrationId);

    /**
     * Hoá đơn của nhiều đơn đăng ký cùng lúc. Hồ sơ 360° gom mọi học viên của một
     * phụ huynh rồi mọi đơn của họ — hỏi từng đơn một là N+1 ngay trên đường render.
     */
    List<Invoice> findByRegistrationRequestIdIn(List<Integer> registrationRequestIds);

    List<Invoice> findByPartnerIdAndStatus(Integer partnerId, InvoiceStatus status);

    @EntityGraph(attributePaths = {"registrationRequest"})
    @Query("SELECT i FROM Invoice i WHERE i.partnerId = :partnerId OR i.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)")
    List<Invoice> findWithDetailsByPartnerId(Integer partnerId);

    /**
     * Truy van invoices theo nhieu partner_id + status + confirmed window.
     *
     * WHY confirmed_at thay vi created_at?
     *   → Revenue chi count khi tien thuc su vao tay zone (status=CONFIRMED, confirmed_at != null).
     *     Invoice PENDING/UPLOADED chua phai revenue thuc → khong tinh vao bao cao.
     *
     * WHY IN clause thay vi JOIN Partner?
     *   → Caller da resolve sn partnerIds (zones can to report) — pass vao truc tiep
     *     tranh subquery cost. Index tren (partner_id, status, confirmed_at) la du.
     */
    /**
     * Tổng tiền THẬT đã thu, gom theo lead nguồn của đơn đăng ký. Nền cho KPI SALES:
     * đối chiếu doanh thu thu được vs expectedValue (số sale hứa lúc chốt) → lộ thổi số.
     * COALESCE để trả 0 thay vì null khi cohort chưa đơn nào CONFIRMED.
     */
    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Invoice i JOIN i.registrationRequest r "
            + "WHERE r.leadId IN :leadIds AND i.status = :status AND i.confirmedAt IS NOT NULL")
    java.math.BigDecimal sumConfirmedByLeadIds(
            @org.springframework.data.repository.query.Param("leadIds") List<Integer> leadIds,
            @org.springframework.data.repository.query.Param("status") InvoiceStatus status);

    @Query("SELECT i FROM Invoice i WHERE i.partnerId IN :partnerIds AND i.status = :status "
            + "AND i.confirmedAt IS NOT NULL AND i.confirmedAt BETWEEN :from AND :to")
    List<Invoice> findConfirmedInRange(
            @org.springframework.data.repository.query.Param("partnerIds") List<Integer> partnerIds,
            @org.springframework.data.repository.query.Param("status") InvoiceStatus status,
            @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from,
            @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);
}
