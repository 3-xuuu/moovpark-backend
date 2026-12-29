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
public interface InvoiceRepository extends JpaRepository<Invoice, Integer>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Invoice> {

    /**
     * Trang hoá đơn theo điều kiện động (PartnerInvoiceController.list) — lọc, sắp xếp, phân trang
     * trong SQL thay vì nạp mọi hoá đơn của tenant rồi làm bằng Java.
     */
    @Override
    @EntityGraph(attributePaths = {"registrationRequest"})
    org.springframework.data.domain.Page<Invoice> findAll(
            org.springframework.data.jpa.domain.Specification<Invoice> spec,
            org.springframework.data.domain.Pageable pageable);


    boolean existsByCustodianNodeIdAndPaymentMethodAndPaymentReferenceAndEnrollmentTransferIdIsNotNull(
            Integer custodianNodeId,com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod paymentMethod,String paymentReference);

    boolean existsByCustodianNodeIdAndPaymentMethodAndPaymentReferenceAndTuitionCreditPaymentHashIsNotNull(
            Integer custodianNodeId,com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod paymentMethod,String paymentReference);

    boolean existsByCustodianNodeIdAndPaymentMethodAndPaymentReference(
            Integer custodianNodeId,com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod paymentMethod,String paymentReference);

    List<Invoice> findByPartnerId(Integer partnerId);

    /** Hoá đơn học phí có yêu cầu VAT (không thuộc đơn khách, vé sự kiện hay nạp điểm) trong cây đơn vị. */
    List<Invoice> findByPartnerIdInAndInvoiceRequestedTrueAndGuestOrderIdIsNullAndEventRegistrationIdIsNullAndPointTopupIdIsNullOrderByCreatedAtDesc(
            java.util.Collection<Integer> partnerIds);

    List<Invoice> findByRegistrationRequestId(Integer registrationRequestId);

    Optional<Invoice> findByTuitionCreditTopupId(Integer topupRequestId);

    boolean existsByMoovPassKeyRegistrationRequestIdAndTuitionCreditTopupIdIsNotNullAndStatus(
            Integer registrationRequestId,InvoiceStatus status);

    /** Hoá đơn nạp thêm buổi của các thẻ MoovPass (A5-01). */
    List<Invoice> findByMoovPassKeyIdIn(java.util.Collection<Integer> moovPassKeyIds);

    Optional<Invoice> findByGuestOrderId(Integer guestOrderId);

    Optional<Invoice> findByEventRegistrationId(Integer eventRegistrationId);

    /** Hoá đơn (chứng từ thu) của các lần nạp điểm — ví điểm W2. */
    List<Invoice> findByPointTopupIdIn(java.util.Collection<Integer> pointTopupIds);

    /**
     * Hoá đơn của nhiều đơn đăng ký cùng lúc. Hồ sơ 360° gom mọi học viên của một
     * phụ huynh rồi mọi đơn của họ — hỏi từng đơn một là N+1 ngay trên đường render.
     */
    List<Invoice> findByRegistrationRequestIdIn(List<Integer> registrationRequestIds);

    /**
     * Hoá đơn học phí (gắn đơn đăng ký) đã thu trong khoảng, kèm đơn để biết học viên và lớp. Nguồn cho hoa hồng tái tục
     * của khoản thu không đi qua phiếu thu: xác nhận tay, link thanh toán cũ.
     */
    @Query("SELECT i FROM Invoice i JOIN FETCH i.registrationRequest r "
            + "WHERE i.partnerId IN :partnerIds AND i.status = :status "
            + "AND i.confirmedAt IS NOT NULL AND i.confirmedAt BETWEEN :from AND :to "
            + "ORDER BY i.confirmedAt, i.id")
    List<Invoice> findConfirmedRegistrationInvoicesInRange(
            @org.springframework.data.repository.query.Param("partnerIds") java.util.Collection<Integer> partnerIds,
            @org.springframework.data.repository.query.Param("status") InvoiceStatus status,
            @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from,
            @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);

    /** Hoá đơn học phí đã thu liền trước {@code before} của một học viên — cho biết khoản thu sau là tái tục và lớp cũ là lớp nào. */
    @Query("SELECT i FROM Invoice i JOIN FETCH i.registrationRequest r "
            + "WHERE r.studentId = :studentId AND i.partnerId IN :partnerIds AND i.status = :status "
            + "AND i.confirmedAt IS NOT NULL AND i.confirmedAt < :before "
            + "ORDER BY i.confirmedAt DESC, i.id DESC")
    List<Invoice> findPreviousConfirmedRegistrationInvoices(
            @org.springframework.data.repository.query.Param("studentId") Integer studentId,
            @org.springframework.data.repository.query.Param("partnerIds") java.util.Collection<Integer> partnerIds,
            @org.springframework.data.repository.query.Param("status") InvoiceStatus status,
            @org.springframework.data.repository.query.Param("before") java.time.LocalDateTime before,
            org.springframework.data.domain.Pageable pageable);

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

    /**
     * Hoá đơn CONFIRMED tính DOANH THU (thống kê tháng, phí nền tảng {@code PlatformFeeCalculator}).
     *
     * <p>Hoá đơn nạp điểm ({@code pointTopupId} khác null) LÀ doanh thu: từ §7.17 doanh thu và royalty ghi lúc
     * nạp (docs/WALLET_POINTS_PLAN.md). Ngược lại loại chứng từ trả bằng điểm ({@code paymentMethod = POINTS}, vd
     * nạp buổi MoovPass trả bằng điểm): tiền đó đã tính ở hoá đơn nạp. Lọc ngay ở query để mọi nơi gọi đều đúng,
     * không phải nhớ lọc lại ở từng service.</p>
     */
    @Query("SELECT i FROM Invoice i WHERE i.partnerId IN :partnerIds AND i.status = :status "
            + "AND i.confirmedAt IS NOT NULL AND i.confirmedAt BETWEEN :from AND :to "
            + "AND (i.paymentMethod IS NULL OR i.paymentMethod <> com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod.POINTS)")
    List<Invoice> findConfirmedInRange(
            @org.springframework.data.repository.query.Param("partnerIds") List<Integer> partnerIds,
            @org.springframework.data.repository.query.Param("status") InvoiceStatus status,
            @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from,
            @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);

    /** TC-E-12: cash one cashier confirmed, whichever branch the order belongs to (it went into their drawer). */
    @Query("SELECT i FROM Invoice i WHERE i.confirmedBy = :cashierId AND i.status = :status "
            + "AND i.paymentMethod = :method AND i.confirmedAt BETWEEN :from AND :to")
    List<Invoice> findByCashier(@org.springframework.data.repository.query.Param("cashierId") Integer cashierId,
            @org.springframework.data.repository.query.Param("status") com.moovpark.moovparkbackend.models.enums.InvoiceStatus status,
            @org.springframework.data.repository.query.Param("method") com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod method,
            @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from, @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);
}
