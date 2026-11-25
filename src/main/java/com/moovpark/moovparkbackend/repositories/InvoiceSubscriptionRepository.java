package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceSubscriptionRepository extends JpaRepository<InvoiceSubscription, Integer> {

    // Unique constraint check — idempotency cho VNPay callback
    Optional<InvoiceSubscription> findByOrderId(String orderId);

    boolean existsByOrderId(String orderId);

    /**
     * Như findByOrderId nhưng SELECT ... FOR UPDATE — chặn race 2 transaction
     * cùng xử lý 1 orderId (vd IPN VNPAY + FE fallback callback, hoặc IPN +
     * reconcile job cùng lúc).
     *
     * WHY PHẢI là lần chạm DB ĐẦU TIÊN tới row này trong transaction?
     * -> handleCallback/reconcileOrder và applyPaidInvoice/markInvoiceTerminal
     *    chạy CÙNG persistence context (propagation REQUIRED). Nếu 1 read
     *    KHÔNG lock (findByOrderId thường) chạm row này trước, Hibernate nạp
     *    entity vào L1 cache — gọi query lock SAU đó vẫn issue SELECT FOR
     *    UPDATE, nhưng Hibernate trả về đúng managed instance đã cache thay vì
     *    hydrate lại, nên PHẢI gọi method này trước bất kỳ read nào khác để
     *    đảm bảo lock được xác lập trước khi transaction thứ 2 có thể chen vào
     *    đọc bản PENDING cũ. Xem PaymentServiceImpl.applyVerification().
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InvoiceSubscription i WHERE i.orderId = :orderId")
    Optional<InvoiceSubscription> findByOrderIdForUpdate(@Param("orderId") String orderId);

    /**
     * Lịch sử mua gói của 1 partner (center) — cho trang Center tự xem hóa đơn
     * subscription của mình, KHÔNG phải qua SYSTEM_ADMIN.
     *
     * WHY findBy derived + OrderBy thay vì @Query?
     *   Chỉ 1 filter (partnerId) + sort cố định createdAt DESC → derived method đủ
     *   diễn đạt, không cần JPQL. Center buy gói nên số invoice/partner nhỏ → list
     *   không phân trang ở MVP; thêm Pageable sau nếu cần.
     */
    List<InvoiceSubscription> findByPartnerIdOrderByCreatedAtDesc(Integer partnerId);

    /** Latest PAID invoice of a purchase type — basis for the upgrade proration credit. */
    Optional<InvoiceSubscription> findFirstByPartnerIdAndPaymentStatusAndPurchaseTypeOrderByPaymentDateDesc(
            Integer partnerId, String paymentStatus, String purchaseType);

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
          AND (:restricted = false OR UPPER(p.country) IN :countries)
    """)
    Page<InvoiceSubscription> searchForAdmin(
            @Param("paymentStatus") String paymentStatus,
            @Param("einvoiceStatus") String einvoiceStatus,
            @Param("invoiceRequested") Boolean invoiceRequested,
            @Param("search") String search,
            @Param("restricted") boolean restricted,
            @Param("countries") java.util.Collection<String> countries,
            Pageable pageable
    );

    /**
     * Như {@link #countByInvoiceRequestedTrueAndEinvoiceStatus} nhưng chỉ tính hoá đơn của tenant ở các nước cho trước
     * (kế toán theo vùng). Hoá đơn không có tenant hoặc tenant không có nước không khớp nước nào khi {@code restricted}.
     */
    @Query("""
        SELECT COUNT(i) FROM InvoiceSubscription i
        LEFT JOIN i.partner p
        WHERE i.invoiceRequested = true AND i.einvoiceStatus = :einvoiceStatus
          AND (:restricted = false OR UPPER(p.country) IN :countries)
    """)
    long countRequestedByEinvoiceStatus(@Param("einvoiceStatus") String einvoiceStatus,
                                        @Param("restricted") boolean restricted,
                                        @Param("countries") java.util.Collection<String> countries);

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

    /**
     * Số lần MỘT khách đã thực sự dùng 1 promo code — trần
     * {@code max_redemptions_per_partner} của PromoService.validateForCheckout.
     *
     * WHY đếm ở đây thay vì bảng promo_redemptions riêng?
     *   invoice_subscriptions đã snapshot promoCodeId + partnerId + paymentStatus.
     *   Đây là nguồn chân lý duy nhất và không thể lệch; thêm bảng phụ chỉ tạo
     *   thêm một chỗ để lệch.
     *
     * WHY chỉ đếm PAID?
     *   Đơn PENDING/FAILED là mã "đã gõ" chứ chưa "đã dùng" — user bỏ ngang
     *   giữa chừng không được phép đốt mất lượt của chính họ.
     */
    long countByPartnerIdAndPromoCodeIdAndPaymentStatus(
            Integer partnerId, Long promoCodeId, String paymentStatus);

    /**
     * Số lần 1 mã affiliate đã được dùng như MÃ GIẢM GIÁ ở checkout — trần
     * {@code discount_max_redemptions} của AffiliateService.resolveCheckoutDiscount.
     *
     * Chỉ đếm đơn PAID (cùng lý do như trên) và chỉ đơn THỰC SỰ ĐƯỢC GIẢM: mã
     * hết quyền giảm giá vẫn gắn referral bình thường và vẫn snapshot code vào
     * invoice với amount 0 — những đơn đó không được tính là đã tiêu 1 lượt.
     */
    @Query("""
        SELECT COUNT(i) FROM InvoiceSubscription i
        WHERE i.affiliateDiscountCode = :code
          AND i.paymentStatus = 'PAID'
          AND i.affiliateDiscountAmount IS NOT NULL
          AND i.affiliateDiscountAmount > 0
    """)
    long countPaidAffiliateDiscountUses(@Param("code") String code);

    /**
     * Batch đếm lượt giảm giá cho MỌI mã affiliate — 1 query cho cả trang
     * /admin/system/affiliate tab Đối tác (thay vì N query theo từng account).
     */
    @Query("""
        SELECT i.affiliateDiscountCode AS code, COUNT(i) AS uses
        FROM InvoiceSubscription i
        WHERE i.affiliateDiscountCode IS NOT NULL
          AND i.paymentStatus = 'PAID'
          AND i.affiliateDiscountAmount IS NOT NULL
          AND i.affiliateDiscountAmount > 0
        GROUP BY i.affiliateDiscountCode
    """)
    List<AffiliateDiscountUsage> countPaidAffiliateDiscountUsesGrouped();

    /** Projection cho {@link #countPaidAffiliateDiscountUsesGrouped()}. */
    interface AffiliateDiscountUsage {
        String getCode();
        long getUses();
    }

    /**
     * Hoá đơn subscription ĐÃ THU trong khoảng [from, to] — nguồn "doanh thu bán
     * gói" cho trang /admin/system/revenue (SYSTEM_ADMIN).
     *
     * WHY lọc theo paymentDate chứ không phải createdAt?
     *   createdAt = lúc tạo đơn (có thể không bao giờ trả). Doanh thu ghi nhận
     *   tại thời điểm TIỀN VỀ. Đơn tạo cuối tháng 6 trả đầu tháng 7 phải tính
     *   vào tháng 7 — cùng nguyên tắc với Invoice.confirmedAt ở luồng học phí.
     *
     * WHY trả entity thay vì SUM() sẵn trong SQL?
     *   Cần group theo currency VÀ theo purchaseType ở tầng service; SUM trong
     *   JPQL sẽ phải viết 2 query riêng. Số invoice subscription nhỏ (mỗi center
     *   mua vài lần/năm) nên load list rẻ hơn là nhân đôi query.
     */
    @Query("""
        SELECT i FROM InvoiceSubscription i
        WHERE i.paymentStatus = 'PAID'
          AND i.paymentDate IS NOT NULL
          AND i.paymentDate BETWEEN :from AND :to
    """)
    List<InvoiceSubscription> findPaidBetween(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to);

    /**
     * Đơn còn PENDING tạo trong khoảng [from, to] — cho job đối soát tự động.
     *
     * WHY giới hạn khoảng thời gian thay vì mọi PENDING?
     *   - to = now - 20': chỉ đụng đơn đã QUA timeout thanh toán (15'), tránh
     *     đối soát đơn user đang trả dở.
     *   - from = now - 24h: bỏ qua đơn quá cũ (user bỏ ngang từ lâu) — VNPAY
     *     querydr cũng không còn dữ liệu hữu ích, tránh quét vô ích mỗi 10'.
     */
    @Query("""
        SELECT i FROM InvoiceSubscription i
        WHERE i.paymentStatus = 'PENDING'
          AND i.createdAt BETWEEN :from AND :to
    """)
    List<InvoiceSubscription> findStalePending(@Param("from") LocalDateTime from,
                                               @Param("to") LocalDateTime to);

    /**
     * Tra invoice theo mã đơn phía provider (Stripe session id / PayPal order id — cột
     * stripe_session_id dùng chung, xem InvoiceSubscription.paymentProvider). Dùng để
     * chặn token PayPal rác TRƯỚC khi gọi API PayPal, và để đọc trạng thái đơn trước
     * khi capture.
     */
    Optional<InvoiceSubscription> findFirstByStripeSessionId(String stripeSessionId);

    /** Đơn PENDING của 1 cổng, tạo trước {@code before} — cho job đóng đơn bỏ dở. */
    @Query("""
        SELECT i FROM InvoiceSubscription i
        WHERE i.paymentStatus = 'PENDING'
          AND i.paymentProvider = :provider
          AND i.createdAt < :before
    """)
    List<InvoiceSubscription> findPendingByProviderCreatedBefore(@Param("provider") String provider,
                                                                 @Param("before") LocalDateTime before);

    /** TC-F-04: unpaid renewal invoices that are overdue by at least the first reminder and still open for dunning. */
    @Query("SELECT i FROM InvoiceSubscription i WHERE i.purchaseType = 'UPGRADE' AND i.paymentStatus IN ('PENDING', 'FAILED') "
            + "AND i.dueDate IS NOT NULL AND i.dueDate <= :cutoff AND i.dunningClosedAt IS NULL AND i.dunningDemotedAt IS NULL "
            + "AND i.partnerId IS NOT NULL ORDER BY i.partnerId, i.dueDate, i.id")
    List<InvoiceSubscription> findOpenOverdueRenewals(@Param("cutoff") LocalDateTime cutoff);

    /** Compare-and-set of the reminder stage: only the caller that advances it may send (idempotent across runs/instances). */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE InvoiceSubscription i SET i.dunningStage = :stage, i.dunningLastSentAt = :now "
            + "WHERE i.id = :id AND i.dunningStage < :stage")
    int advanceDunningStage(@Param("id") Integer id, @Param("stage") int stage, @Param("now") LocalDateTime now);

    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE InvoiceSubscription i SET i.dunningDemotedAt = :now WHERE i.id = :id AND i.dunningDemotedAt IS NULL")
    int markDunningDemoted(@Param("id") Integer id, @Param("now") LocalDateTime now);

    /** A paid purchase supersedes every other open renewal invoice of the partner. */
    @org.springframework.data.jpa.repository.Modifying
    @Query("UPDATE InvoiceSubscription i SET i.dunningClosedAt = :now WHERE i.partnerId = :partnerId "
            + "AND i.paymentStatus IN ('PENDING', 'FAILED') AND i.dunningClosedAt IS NULL AND i.dueDate IS NOT NULL")
    int closeOpenDunning(@Param("partnerId") Integer partnerId, @Param("now") LocalDateTime now);

    /** Is the partner still inside the post-expiry grace window for an unpaid renewal of its current plan? */
    @Query("SELECT COUNT(i) > 0 FROM InvoiceSubscription i WHERE i.partnerId = :partnerId AND i.purchaseType = 'UPGRADE' "
            + "AND i.paymentStatus IN ('PENDING', 'FAILED') AND i.planName = :planName AND i.dueDate IS NOT NULL "
            + "AND i.dueDate >= :graceCutoff AND i.dunningClosedAt IS NULL AND i.dunningDemotedAt IS NULL")
    boolean existsRenewalInGrace(@Param("partnerId") Integer partnerId, @Param("planName") String planName,
                                 @Param("graceCutoff") LocalDateTime graceCutoff);
}
