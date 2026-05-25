package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvoiceSubscriptionRepository extends JpaRepository<InvoiceSubscription, Integer> {

    // Unique constraint check — idempotency cho VNPay callback
    Optional<InvoiceSubscription> findByOrderId(String orderId);

    boolean existsByOrderId(String orderId);

    /**
     * Admin search invoice — full filter cho trang /admin/system/invoices.
     *
     * WHY 1 query @Query thay vi nhieu derived methods?
     *   Co 4 filter co the doc lap: paymentStatus, einvoiceStatus, invoiceRequested,
     *   search (orderId/companyName/taxCode/partnerName). Derived methods se sinh
     *   ra 2^4 = 16 to hop → khong maintain duoc. JPQL voi NULL-check pattern
     *   ("(:param IS NULL OR field = :param)") cho phep 1 query handle moi
     *   combination, EF/JPA optimize constant prune tot.
     *
     * WHY LEFT JOIN partner thay vi @EntityGraph?
     *   Can search theo partner.name (chuoi tu do). LEFT JOIN cho phep alias `p`
     *   dung trong WHERE; @EntityGraph chi eager-fetch, khong cho filter join.
     *   LEFT (khong INNER) vi mot so invoice cu co partnerId=null (data legacy)
     *   — INNER se filter mat row do.
     *
     * Filter semantics:
     *   - paymentStatus / einvoiceStatus / invoiceRequested: NULL = khong loc
     *   - search: NULL hoac blank = khong loc; nguoc lai LIKE '%search%' tren
     *     orderId, companyName, taxCode, partner.name (case-insensitive qua LOWER)
     */
    @Query("""
        SELECT i FROM InvoiceSubscription i
        LEFT JOIN i.partner p
        WHERE (:paymentStatus IS NULL OR i.paymentStatus = :paymentStatus)
          AND (:einvoiceStatus IS NULL OR i.einvoiceStatus = :einvoiceStatus)
          AND (:invoiceRequested IS NULL OR i.invoiceRequested = :invoiceRequested)
          AND (
            :search IS NULL OR :search = ''
            OR LOWER(i.orderId)     LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(i.companyName, '')) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(i.taxCode, ''))     LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(COALESCE(p.name, ''))        LIKE LOWER(CONCAT('%', :search, '%'))
          )
    """)
    Page<InvoiceSubscription> searchForAdmin(
            @Param("paymentStatus") String paymentStatus,
            @Param("einvoiceStatus") String einvoiceStatus,
            @Param("invoiceRequested") Boolean invoiceRequested,
            @Param("search") String search,
            Pageable pageable
    );

    /**
     * Count nhanh cho admin dashboard widgets — KHONG load entity, chi count.
     *
     * WHY tach khoi searchForAdmin?
     *   searchForAdmin tra Page<Entity> da include totalCount nhung cho 1 query.
     *   Widget "X hoa don cho xuat" can multi-status counts (PENDING, ISSUED,
     *   FAILED) hien dong thoi — goi 3 lan search() lang phi vi load entity du
     *   khong show. Count() chi 1 row tra ve, COUNT(*) khong scan column khac.
     */
    long countByInvoiceRequestedTrueAndEinvoiceStatus(String einvoiceStatus);
}
