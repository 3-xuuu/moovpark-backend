package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RevenueLedgerRepository extends JpaRepository<RevenueLedger, Integer> {

    /** TC-E-13 ledger rows for a whole tenant tree (complex_id = root). Newest first, id as tiebreaker for stable paging. */
    @Query("""
            SELECT r FROM RevenueLedger r
            WHERE r.complexId = :complexId AND r.occurredAt BETWEEN :from AND :to
              AND (:currency IS NULL OR r.currencyCode = :currency)
            ORDER BY r.occurredAt DESC, r.id DESC
            """)
    org.springframework.data.domain.Page<RevenueLedger> pageComplex(@Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("currency") String currency, org.springframework.data.domain.Pageable pageable);

    /** Same for a single branch (zone_id) caller, who must never see sibling branches' rows. */
    @Query("""
            SELECT r FROM RevenueLedger r
            WHERE r.zoneId = :zoneId AND r.occurredAt BETWEEN :from AND :to
              AND (:currency IS NULL OR r.currencyCode = :currency)
            ORDER BY r.occurredAt DESC, r.id DESC
            """)
    org.springframework.data.domain.Page<RevenueLedger> pageZone(@Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
            @Param("currency") String currency, org.springframework.data.domain.Pageable pageable);

    /** Include NULL and negative/zero rows: cancellation does not establish a currency. */
    @Query("""
            SELECT r.currencyCode, COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.currencyCode
            """)
    List<Object[]> currencyGroupsComplex(@Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            SELECT r.currencyCode, COUNT(r)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.currencyCode
            """)
    List<Object[]> currencyGroupsZone(@Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Additive multi-currency totals; NULL and every label stay separate. */
    @Query("""
            SELECT r.currencyCode, SUM(r.grossAmount), SUM(r.complexNet), COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.currencyCode
            ORDER BY r.currencyCode
            """)
    List<Object[]> currencyTotalsComplex(@Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            SELECT r.currencyCode, SUM(r.grossAmount), SUM(r.zoneNet), COUNT(r)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.currencyCode
            ORDER BY r.currencyCode
            """)
    List<Object[]> currencyTotalsZone(@Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Keep zone and NULL currency evidence separate from frozen settlement snapshots. */
    @Query("""
            SELECT r.zoneId, r.currencyCode, COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.zoneId, r.currencyCode
            """)
    List<Object[]> settlementCurrencyGroupsComplex(@Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Match executive revenue trend scope, retaining NULL and zero/negative evidence. */
    @Query(value = """
            SELECT r.currency_code, COUNT(*)
            FROM revenue_ledger r
            WHERE r.complex_id = :rootId
              AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
              AND r.occurred_at BETWEEN :from AND :to
            GROUP BY r.currency_code
            """, nativeQuery = true)
    List<Object[]> currencyGroupsForExecutiveTrend(@Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds,
            @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RevenueLedger r WHERE r.id = :id")
    java.util.Optional<RevenueLedger> findByIdForUpdate(@Param("id") Integer id);

    @Query("SELECT COALESCE(-SUM(r.grossAmount), 0) FROM RevenueLedger r WHERE r.reversesEntryId = :id")
    BigDecimal refundedForOriginal(@Param("id") Integer id);

    @Query("SELECT COALESCE(-SUM(r.complexNet), 0) FROM RevenueLedger r WHERE r.reversesEntryId = :id")
    BigDecimal refundedComplexForOriginal(@Param("id") Integer id);

    interface BranchTrendRow {
        Integer getBranchId();
        java.time.LocalDate getBucket();
        java.math.BigDecimal getValue();
    }

    @Query(value = """
            SELECT COALESCE(r.zone_id, r.complex_id) AS branchId,
                   CAST(date_trunc(:granularity, r.occurred_at) AS date) AS bucket,
                   SUM(r.gross_amount) AS value
            FROM revenue_ledger r
            WHERE r.complex_id = :rootId
              AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
              AND r.occurred_at BETWEEN :from AND :to
            GROUP BY 1, 2
            ORDER BY bucket, branchId
            """, nativeQuery = true)
    List<BranchTrendRow> revenueTrend(@Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds, @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to, @Param("granularity") String granularity);

    interface BranchCountTrendRow {
        Integer getBranchId();
        java.time.LocalDate getBucket();
        Long getValue();
    }

    /**
     * Học viên nghỉ theo thời gian: đơn huỷ-đảo-toàn-bộ (REGISTRATION_REVERSAL, đơn nhập nhầm) CỘNG các lần rút lớp theo luật
     * §12.6 ({@code enrollment_exits} có đơn đã thu tiền). Hai nguồn không giao nhau: rút lớp giữ doanh thu nên không sinh
     * dòng REGISTRATION_REVERSAL.
     */
    @Query(value = """
            SELECT t.branchId AS branchId, t.bucket AS bucket, CAST(SUM(t.value) AS BIGINT) AS value
            FROM (
                SELECT COALESCE(r.zone_id, r.complex_id) AS branchId,
                       CAST(date_trunc(:granularity, r.occurred_at) AS date) AS bucket,
                       COUNT(*) AS value
                FROM revenue_ledger r
                WHERE r.complex_id = :rootId
                  AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
                  AND r.source_type = 'REGISTRATION_REVERSAL'
                  AND r.occurred_at BETWEEN :from AND :to
                GROUP BY 1, 2
                UNION ALL
                SELECT x.partner_id AS branchId,
                       CAST(date_trunc(:granularity, x.created_at) AS date) AS bucket,
                       COUNT(*) AS value
                FROM enrollment_exits x
                WHERE x.partner_id IN (:branchIds)
                  AND x.registration_request_id IS NOT NULL
                  AND x.created_at BETWEEN :from AND :to
                GROUP BY 1, 2
            ) t
            GROUP BY t.branchId, t.bucket
            ORDER BY t.bucket, t.branchId
            """, nativeQuery = true)
    List<BranchCountTrendRow> reversalTrend(@Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds, @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to, @Param("granularity") String granularity);

    /**
     * WHY: Idempotent guard — check entry goc da ton tai chua truoc khi insert
     * (vd: replay confirmInvoice). 1 registration co the co toi da 2 entry:
     * REGISTRATION_FEE + REGISTRATION_REVERSAL — phai phan biet bang sourceType.
     */
    boolean existsBySourceTypeAndSourceRefId(RevenueSourceType sourceType, Integer sourceRefId);

    /** Dòng tiêu điểm (+ dòng đảo) của một root trong kỳ — nguồn 3 của {@code PlatformFeeCalculator} (Q6). */
    List<RevenueLedger> findByComplexIdAndSourceTypeInAndOccurredAtBetween(
            Integer complexId, java.util.Collection<RevenueSourceType> sourceTypes,
            LocalDateTime from, LocalDateTime to);

    /**
     * Roll-up doanh thu Complex trong time range — query chinh cua dashboard.
     * Su dung index IX_revenue_ledger_complex_time, projection vao primitive
     * de tranh load entity.
     */
    @Query("""
            SELECT r.sourceType, SUM(r.complexNet)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.sourceType
            """)
    List<Object[]> sumComplexNetGroupBySourceType(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /**
     * Roll-up doanh thu Zone trong time range — query Partner dashboard.
     */
    @Query("""
            SELECT COALESCE(SUM(r.zoneNet), 0)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId
              AND r.occurredAt BETWEEN :from AND :to
            """)
    BigDecimal sumZoneNet(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    List<RevenueLedger> findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(
            RevenueSourceType sourceType, Integer sourceRefId);

    List<RevenueLedger> findBySourceTypeAndSourceRefIdInOrderByOccurredAtAsc(
            RevenueSourceType sourceType, java.util.Collection<Integer> sourceRefIds);

    /**
     * Breakdown chi tiet theo source_type cho 1 Complex trong time range.
     * <p>
     * WHY tra ve gross + complexNet + count cung luc thay vi 3 query rieng:
     *   - Cung scan index, cung filter clause -> SQL Server gop vao 1 plan.
     *   - FE/Service can ca 3 chi so de render KPI breakdown.
     *
     * Projection: [sourceType, sumGross, sumComplexNet, entryCount].
     */
    @Query("""
            SELECT r.sourceType,
                   COALESCE(SUM(r.grossAmount), 0),
                   COALESCE(SUM(r.complexNet), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.sourceType
            """)
    List<Object[]> breakdownComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> breakdownComplex(Integer complexId, LocalDateTime from, LocalDateTime to) {
        return breakdownComplex(complexId, from, to, null);
    }

    /**
     * Breakdown cho 1 Zone — chi tinh phan zone_net (phan Zone thuc su giu).
     * Filter zone_id NOT NULL la implicit vi equality voi :zoneId.
     */
    @Query("""
            SELECT r.sourceType,
                   COALESCE(SUM(r.grossAmount), 0),
                   COALESCE(SUM(r.zoneNet), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.sourceType
            """)
    List<Object[]> breakdownZone(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> breakdownZone(Integer zoneId, LocalDateTime from, LocalDateTime to) {
        return breakdownZone(zoneId, from, to, null);
    }

    /**
     * Daily trend cho Complex — group by date (DATE(occurred_at)).
     * <p>
     * WHY truncate occurred_at sang DATE thay vi LocalDateTime:
     *   - Bieu do dashboard plot theo NGAY, khong phai theo giay.
     *   - SQL Server CAST(occurred_at AS DATE) dung index neu order luu lai dung.
     *
     * Projection: [date, sumComplexNet, sumGross].
     * <p>
     * WHY them sumGross: trang /admin/revenue ve bieu do theo GROSS (dong bo voi
     *   KPI + breakdown deu gross). complex_net cho hoc phi = 0 (commission 0% →
     *   toan bo ve zone_net) nen neu plot complex_net thi Center/Complex thay
     *   bieu do ~rong du gross lon. net van giu cho widget (basis net).
     */
    @Query(value = """
            SELECT CAST(occurred_at AS DATE) AS day,
                   COALESCE(SUM(complex_net), 0) AS net,
                   COALESCE(SUM(gross_amount), 0) AS gross
            FROM revenue_ledger
            WHERE complex_id = :complexId
              AND occurred_at BETWEEN :from AND :to
              AND (CAST(:currency AS varchar) IS NULL OR currency_code = :currency)
            GROUP BY CAST(occurred_at AS DATE)
            ORDER BY day ASC
            """, nativeQuery = true)
    List<Object[]> dailyTrendComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> dailyTrendComplex(Integer complexId, LocalDateTime from, LocalDateTime to) {
        return dailyTrendComplex(complexId, from, to, null);
    }

    /** Daily trend cho Zone — projection: [date, sumZoneNet, sumGross]. */
    @Query(value = """
            SELECT CAST(occurred_at AS DATE) AS day,
                   COALESCE(SUM(zone_net), 0) AS net,
                   COALESCE(SUM(gross_amount), 0) AS gross
            FROM revenue_ledger
            WHERE zone_id = :zoneId
              AND occurred_at BETWEEN :from AND :to
              AND (CAST(:currency AS varchar) IS NULL OR currency_code = :currency)
            GROUP BY CAST(occurred_at AS DATE)
            ORDER BY day ASC
            """, nativeQuery = true)
    List<Object[]> dailyTrendZone(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> dailyTrendZone(Integer zoneId, LocalDateTime from, LocalDateTime to) {
        return dailyTrendZone(zoneId, from, to, null);
    }

    /**
     * Top zones theo doanh thu net trong 1 Complex — cho widget "Zone hang dau".
     * Loai bo entry zone_id NULL (MoovPass standalone do Complex root phat hanh).
     * Projection: [zoneId, sumZoneNet, entryCount].
     */
    @Query("""
            SELECT r.zoneId,
                   COALESCE(SUM(r.zoneNet), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.zoneId IS NOT NULL
              AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.zoneId
            ORDER BY COALESCE(SUM(r.zoneNet), 0) DESC
            """)
    List<Object[]> topZonesByComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /**
     * Per-partner breakdown cho 1 Complex: group theo zone_id, sum gross (tong
     * dong tien chay qua tung Zone). Bucket {@code zone_id = NULL} la doanh thu
     * TRUC TIEP cua Complex root (MoovPass standalone / top-up do chinh Complex
     * phat hanh) — service se gan ten root cho dong nay.
     * <p>
     * <b>C12 signed net revenue:</b> include every ledger source, including
     * reversals, refunds and internal reallocations. Contributions must sum to
     * the same grossTotal as the source breakdown; this is not a cash receipt view.
     * <p>
     * <b>WHY sum gross (khong sum zone_net):</b> gross = tong tien chay qua partner,
     * con so so sanh dong gop on dinh. Voi root bucket, zone_net = 0 nhung gross > 0
     * (MoovPass standalone) → gross moi the hien dung doanh thu cua root.
     * <p>
     * Projection: [zoneId (nullable), sumGross, entryCount].
     */
    @Query("""
            SELECT r.zoneId,
                   COALESCE(SUM(r.grossAmount), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.zoneId
            ORDER BY COALESCE(SUM(r.grossAmount), 0) DESC
            """)
    List<Object[]> partnerBreakdownComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> partnerBreakdownComplex(Integer complexId, LocalDateTime from, LocalDateTime to) {
        return partnerBreakdownComplex(complexId, from, to, null);
    }

    /**
     * L5 — tiền do tung chi nhanh BAN, chia theo node dang GIU, cho 1 root.
     * <p>
     * WHY chi zone_id NOT NULL: cau hoi la "root dang giu ho chi nhanh bao nhieu" — khoan
     * root tu ban thi root tu giu, khong phat sinh cong no noi bo.
     * WHY loai reversal: huy khong dong nghia hoan tien (RegistrationServiceImpl.cancelConfirmed)
     * — tien van dang nam o node giu. C12 revenue contributions use a separate signed basis.
     * C12/A11-04: a verified REFUNDED_OUTSIDE exit is a real payout and reduces custody.
     * <p>
     * <p>
     * C12: custody sums evidenced {@code cash_movement_amount}, not gross. A NULL cash row falls back to gross only for
     * sources that can never reuse tuition credit (ordinary receipts, point flows); any other NULL row is counted as
     * unclassified so the reader can stop with review-required instead of treating reused credit as new money.
     * <p>
     * Projection: [zoneId, custodianNodeId (nullable = du lieu truoc V7), sumCash, unclassifiedRows].
     */
    @Query("""
            SELECT r.zoneId, r.custodianNodeId, COALESCE(SUM(CASE WHEN r.cashMovementAmount IS NOT NULL THEN r.cashMovementAmount
                        WHEN r.sourceType IN :cashSources THEN r.grossAmount
                        ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN r.cashMovementAmount IS NULL AND r.grossAmount <> 0
                        AND r.sourceType NOT IN :cashSources
                        THEN 1 ELSE 0 END), 0)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.zoneId IS NOT NULL
              AND (r.sourceType NOT IN :excluded
                   OR (r.sourceType = com.moovpark.moovparkbackend.models.enums.RevenueSourceType.ENROLLMENT_REFUND
                       AND EXISTS (SELECT x.id FROM EnrollmentExit x WHERE x.id = r.sourceRefId
                           AND x.outcome = com.moovpark.moovparkbackend.models.enums.ExitOutcome.REFUNDED_OUTSIDE)))
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.zoneId, r.custodianNodeId
            """)
    List<Object[]> custodyByBranchComplex(
            @Param("complexId") Integer complexId,
            @Param("excluded") java.util.Collection<RevenueSourceType> excluded,
            @Param("cashSources") java.util.Collection<RevenueSourceType> cashSources,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> custodyByBranchComplex(Integer complexId, java.util.Collection<RevenueSourceType> excluded, java.util.Collection<RevenueSourceType> cashSources, LocalDateTime from, LocalDateTime to) {
        return custodyByBranchComplex(complexId, excluded, cashSources, from, to, null);
    }

    /** L5 — ban cho 1 chi nhanh. Projection: [custodianNodeId (nullable), sumCash, unclassifiedRows] (see {@link #custodyByBranchComplex}). */
    @Query("""
            SELECT r.custodianNodeId, COALESCE(SUM(CASE WHEN r.cashMovementAmount IS NOT NULL THEN r.cashMovementAmount
                        WHEN r.sourceType IN :cashSources THEN r.grossAmount
                        ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN r.cashMovementAmount IS NULL AND r.grossAmount <> 0
                        AND r.sourceType NOT IN :cashSources
                        THEN 1 ELSE 0 END), 0)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId
              AND (r.sourceType NOT IN :excluded
                   OR (r.sourceType = com.moovpark.moovparkbackend.models.enums.RevenueSourceType.ENROLLMENT_REFUND
                       AND EXISTS (SELECT x.id FROM EnrollmentExit x WHERE x.id = r.sourceRefId
                           AND x.outcome = com.moovpark.moovparkbackend.models.enums.ExitOutcome.REFUNDED_OUTSIDE)))
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.custodianNodeId
            """)
    List<Object[]> custodyZone(
            @Param("zoneId") Integer zoneId,
            @Param("excluded") java.util.Collection<RevenueSourceType> excluded,
            @Param("cashSources") java.util.Collection<RevenueSourceType> cashSources,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> custodyZone(Integer zoneId, java.util.Collection<RevenueSourceType> excluded, java.util.Collection<RevenueSourceType> cashSources, LocalDateTime from, LocalDateTime to) {
        return custodyZone(zoneId, excluded, cashSources, from, to, null);
    }

    // ──────────────────── P3: đối soát root ↔ chi nhánh (§10) ────────────────────

    /**
     * P3 — doanh thu ghi sổ và hoa hồng của từng chi nhánh trong 1 kỳ, cho 1 root.
     * <p>
     * WHY {@code SUM(complex_net)} chính là hoa hồng: từ P3 {@code complex_net} luôn là
     * PHẦN CỦA ROOT (xem {@code RevenueLedgerServiceImpl.splitNet}), nên với dòng có
     * {@code zone_id} thì nó đúng bằng hoa hồng theo tỷ lệ ĐÃ SNAPSHOT lúc ghi sổ. Không
     * nhân lại tỷ lệ hiện hành ở tầng báo cáo — đổi tỷ lệ không được sửa số kỳ đã qua.
     * <p>
     * WHY KHÔNG loại dòng đảo (khác {@link #custodyByBranchComplex}): huỷ đăng ký thì
     * hoa hồng cũng phải huỷ theo. Dòng đảo mang {@code complex_net} âm nên chỉ cần cộng
     * tất cả. Ngược lại, câu hỏi "tiền đang nằm ở đâu" thì huỷ không làm tiền rời két, nên
     * phần custody vẫn loại dòng đảo.
     * <p>
     * Projection: [zoneId, sumGross, sumComplexNet, entryCount].
     */
    @Query("""
            SELECT r.zoneId,
                   COALESCE(SUM(r.grossAmount), 0),
                   COALESCE(SUM(r.complexNet), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.zoneId IS NOT NULL
              AND r.occurredAt BETWEEN :from AND :to
            GROUP BY r.zoneId
            """)
    List<Object[]> settlementByBranchComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /** P3 — cùng số liệu cho 1 chi nhánh. Projection: [sumGross, sumComplexNet, entryCount]. */
    @Query("""
            SELECT COALESCE(SUM(r.grossAmount), 0),
                   COALESCE(SUM(r.complexNet), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.zoneId = :zoneId
              AND r.occurredAt BETWEEN :from AND :to
            """)
    List<Object[]> settlementForBranch(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /**
     * P3 — phần ROOT TỰ BÁN trong kỳ ({@code zone_id IS NULL}): tab "Bán tại tổ hợp" của
     * trang Doanh thu và dòng "root tự bán" của trang Đối soát. Projection:
     * [sourceType, sumGross, entryCount].
     */
    @Query("""
            SELECT r.sourceType,
                   COALESCE(SUM(r.grossAmount), 0),
                   COUNT(r)
            FROM RevenueLedger r
            WHERE r.complexId = :complexId
              AND r.zoneId IS NULL
              AND r.occurredAt BETWEEN :from AND :to
              AND (CAST(:currency AS string) IS NULL OR r.currencyCode = :currency)
            GROUP BY r.sourceType
            """)
    List<Object[]> rootOwnSalesComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("currency") String currency
    );

    default List<Object[]> rootOwnSalesComplex(Integer complexId, LocalDateTime from, LocalDateTime to) {
        return rootOwnSalesComplex(complexId, from, to, null);
    }

    // ──────────────────── Executive Dashboard (docs/EXECUTIVE_DASHBOARD_PLAN.md) ────────────────────

    /**
     * Gross revenue theo branch, ca ky hien tai lan ky truoc trong 1 round-trip
     * (FILTER) — nguon cua RevenueMetricProvider.
     * <p>
     * WHY COALESCE(zone_id, complex_id) lam khoa nhom: doanh thu Complex root phat
     * hanh truc tiep (MoovPass standalone) co zone_id NULL — gan ve rootId de root
     * xuat hien nhu 1 "branch" trong ma tran thay vi bien mat. Mirror
     * {@link #partnerBreakdownComplex} (service gan ten root cho dong nay).
     * <p>
     * C12: sum every signed ledger row, matching source and partner revenue
     * breakdowns. Reversals reduce revenue and independently contribute to the
     * churn count in {@link #aggregateReversalCountByBranch}; those measures
     * describe different effects of the same event.
     * <p>
     * WHY vua loc {@code complex_id = :rootId} VUA {@code IN (:branchIds)}: rootId
     * gioi han dung 1 cay tenant (COALESCE zone_id/complex_id chi dung nghia trong
     * 1 cay); branchIds la {@code CallerContext.visiblePartnerIds()} — BRANCH_OWNER
     * chi co 1 phan tu. Loc o SQL (khong phai loc lai o Java sau khi nhan ve) de
     * caller chi-1-branch KHONG BAO GIO nhan du lieu cua branch anh em tu tang
     * DB — dung nguyen tac "intersect vao cau truc query" o
     * docs/EXECUTIVE_DASHBOARD_PLAN.md §3.6.
     */
    @Query(value = """
            SELECT COALESCE(r.zone_id, r.complex_id)                                                       AS branchId,
                   COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at BETWEEN :from AND :to), 0)     AS curValue,
                   COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at BETWEEN :prevFrom AND :prevTo), 0) AS prevValue
            FROM revenue_ledger r
            WHERE r.complex_id = :rootId
              AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
              AND r.occurred_at BETWEEN :prevFrom AND :to
            GROUP BY COALESCE(r.zone_id, r.complex_id)
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateGrossByBranch(
            @Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds,
            @Param("prevFrom") LocalDateTime prevFrom,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("prevTo") LocalDateTime prevTo
    );

    /**
     * TC-E-18: same as {@link #aggregateGrossByBranch} but only rows labelled {@code :currency}. WHY a separate
     * method instead of "(:currency IS NULL OR ...)": a null bind on a native Postgres query loses its type, and the
     * unfiltered default must stay byte-for-byte the query it was. Current and previous period are both read in the
     * same currency, so the delta never compares two different currencies.
     */
    @Query(value = """
            SELECT COALESCE(r.zone_id, r.complex_id)                                                       AS branchId,
                   COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at BETWEEN :from AND :to), 0)     AS curValue,
                   COALESCE(SUM(r.gross_amount) FILTER (WHERE r.occurred_at BETWEEN :prevFrom AND :prevTo), 0) AS prevValue
            FROM revenue_ledger r
            WHERE r.complex_id = :rootId
              AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
              AND r.occurred_at BETWEEN :prevFrom AND :to
              AND r.currency_code = :currency
            GROUP BY COALESCE(r.zone_id, r.complex_id)
            """, nativeQuery = true)
    List<BranchAmountRow> aggregateGrossByBranch(
            @Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds,
            @Param("prevFrom") LocalDateTime prevFrom,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("prevTo") LocalDateTime prevTo,
            @Param("currency") String currency
    );

    /** TC-E-18: executive revenue trend restricted to one currency (no conversion). */
    @Query(value = """
            SELECT COALESCE(r.zone_id, r.complex_id) AS branchId,
                   CAST(date_trunc(:granularity, r.occurred_at) AS date) AS bucket,
                   SUM(r.gross_amount) AS value
            FROM revenue_ledger r
            WHERE r.complex_id = :rootId
              AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
              AND r.occurred_at BETWEEN :from AND :to
              AND r.currency_code = :currency
            GROUP BY 1, 2
            ORDER BY bucket, branchId
            """, nativeQuery = true)
    List<BranchTrendRow> revenueTrend(@Param("rootId") Integer rootId,
                                      @Param("branchIds") List<Integer> branchIds,
                                      @Param("from") LocalDateTime from,
                                      @Param("to") LocalDateTime to,
                                      @Param("granularity") String granularity,
                                      @Param("currency") String currency);

    /**
     * So hoc sinh nghi hoc theo branch cho EnrollmentMetricProvider: don huy-dao-toan-bo (REGISTRATION_REVERSAL, xem doc
     * comment RevenueSourceType.REGISTRATION_REVERSAL) CONG cac lan rut lop theo luat 12.6 (enrollment_exits co don da thu
     * tien) — rut lop giu doanh thu nen khong sinh dong REVERSAL.
     * Cung quy uoc COALESCE zone_id/complex_id + loc branchIds nhu {@link #aggregateGrossByBranch}.
     */
    @Query(value = """
            SELECT t.branchId AS branchId,
                   CAST(SUM(t.curValue) AS BIGINT)  AS curValue,
                   CAST(SUM(t.prevValue) AS BIGINT) AS prevValue
            FROM (
                SELECT COALESCE(r.zone_id, r.complex_id)                                          AS branchId,
                       COUNT(*) FILTER (WHERE r.occurred_at BETWEEN :from AND :to)                 AS curValue,
                       COUNT(*) FILTER (WHERE r.occurred_at BETWEEN :prevFrom AND :prevTo)         AS prevValue
                FROM revenue_ledger r
                WHERE r.complex_id = :rootId
                  AND COALESCE(r.zone_id, r.complex_id) IN (:branchIds)
                  AND r.source_type = 'REGISTRATION_REVERSAL'
                  AND r.occurred_at BETWEEN :prevFrom AND :to
                GROUP BY COALESCE(r.zone_id, r.complex_id)
                UNION ALL
                SELECT x.partner_id                                                                AS branchId,
                       COUNT(*) FILTER (WHERE x.created_at BETWEEN :from AND :to)                  AS curValue,
                       COUNT(*) FILTER (WHERE x.created_at BETWEEN :prevFrom AND :prevTo)          AS prevValue
                FROM enrollment_exits x
                WHERE x.partner_id IN (:branchIds)
                  AND x.registration_request_id IS NOT NULL
                  AND x.created_at BETWEEN :prevFrom AND :to
                GROUP BY x.partner_id
            ) t
            GROUP BY t.branchId
            """, nativeQuery = true)
    List<BranchCountRow> aggregateReversalCountByBranch(
            @Param("rootId") Integer rootId,
            @Param("branchIds") List<Integer> branchIds,
            @Param("prevFrom") LocalDateTime prevFrom,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("prevTo") LocalDateTime prevTo
    );

    /** Projection tien te: [branchId, curValue, prevValue] — dung cho BigDecimal. */
    interface BranchAmountRow {
        Integer getBranchId();
        BigDecimal getCurValue();
        BigDecimal getPrevValue();
    }

    /** Projection dem: [branchId, curValue, prevValue] — dung cho so luong (COUNT). */
    interface BranchCountRow {
        Integer getBranchId();
        Long getCurValue();
        Long getPrevValue();
    }
}
