package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MoovPassScanLogRepository extends JpaRepository<MoovPassScanLog, Integer> {

    /** Thẻ đã quét lần nào chưa — Migration Center không rollback thẻ đã dùng. */
    boolean existsByMoovPassKeyId(Integer moovPassKeyId);

    /** Số lượt quét của 1 nhóm thẻ trong khoảng NGÀY LOCAL (báo cáo AI). */
    long countByMoovPassKeyIdInAndScannedDateBetween(java.util.List<Integer> keyIds, java.time.LocalDate from, java.time.LocalDate to);

    // WHY: Quy về PartnerId duy nhất (Aggregate Root).
    boolean existsByMoovPassKeyIdAndPartnerIdAndScannedDate(
            Integer moovPassKeyId, Integer partnerId, LocalDate scannedDate);

    /**
     * Lan scan gan nhat cua 1 pass — dung de hien thi "lastScanAt" trong
     * Lookup info screen (app_moovpass khi staff tra cuu pass de tim be lac).
     *
     * <p>WHY findFirst voi OrderByCreatedAtDesc: chi can 1 row, lay theo
     * timestamp moi nhat. JPA tu generate query "SELECT TOP 1 ... ORDER BY desc".</p>
     */
    java.util.Optional<MoovPassScanLog> findFirstByMoovPassKeyIdOrderByCreatedAtDesc(Integer moovPassKeyId);

    @EntityGraph(attributePaths = {"moovPassKey", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @EntityGraph(attributePaths = {"moovPassKey", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.partnerId IN :partnerIds
              AND s.createdAt BETWEEN :from AND :to
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdsAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @EntityGraph(attributePaths = {"moovPassKey", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.partnerId IN :partnerIds
              AND s.staffId = :staffId
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdsAndStaffIdAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("staffId") Integer staffId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("SELECT s FROM MoovPassScanLog s " +
            "JOIN FETCH s.moovPassKey " +
            "WHERE s.staffId = :staffId " +
            "AND s.createdAt >= :startOfDay AND s.createdAt < :startOfTomorrow " +
            "ORDER BY s.createdAt DESC")
    List<MoovPassScanLog> findTodayLogsByStaffId(
            @Param("staffId") Integer staffId,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("startOfTomorrow") LocalDateTime startOfTomorrow
    );

    long countByStaffIdAndCreatedAtBetween(Integer staffId, LocalDateTime startOfDay, LocalDateTime startOfTomorrow);

    /**
     * Dem scan theo NGAY LOCAL (scannedDate) — robust voi timezone.
     *
     * <p>WHY dem theo scannedDate thay vi createdAt: scannedDate la LocalDate
     * snapshot "ngay lam viec local" tai luc quet (tinh theo mui gio partner,
     * xem {@link com.moovpark.moovparkbackend.utils.TimeZoneResolver}). createdAt
     * luu UTC → so voi window gio-VN gay lech 7-8h, lam scan dau ngay local bi
     * dem nham sang ngay khac (count check-in khong nhay sau khi quet thanh cong).
     * scannedDate khong dinh timezone o thoi diem doc → dem chinh xac moi market.</p>
     */
    long countByStaffIdAndScannedDate(Integer staffId, LocalDate scannedDate);

    /**
     * Logs theo khoang NGAY LOCAL (scannedDate, inclusive ca 2 dau). Dung cho
     * today-history (from == to) va recent-history (N ngay). JOIN FETCH key de
     * tranh N+1 khi map keyCode/passType.
     */
    @Query("SELECT s FROM MoovPassScanLog s " +
            "JOIN FETCH s.moovPassKey " +
            "WHERE s.staffId = :staffId " +
            "AND s.scannedDate BETWEEN :fromDate AND :toDate " +
            "ORDER BY s.createdAt DESC")
    List<MoovPassScanLog> findByStaffIdAndScannedDateRange(
            @Param("staffId") Integer staffId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    long countByStaffId(Integer staffId);

    @EntityGraph(attributePaths = {"moovPassKey"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.moovPassKey.studentId IN :studentIds
              AND s.partnerId IN :partnerIds
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.moovPassKey.studentId ASC, s.scannedDate ASC
            """)
    List<MoovPassScanLog> findChurnRiskEvidence(
            @Param("studentIds") List<Integer> studentIds,
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    /**
     * Aggregate distinct keys scan PER DAY trong khoang thoi gian.
     *
     * WHY: DashboardServiceImpl truoc do load 10K+ scan logs vao memory roi loop
     *      30 ngay × stream filter+distinct → O(n × days), CPU + GC pressure cao.
     *      Query nay GROUP BY DATE(createdAt) tai DB - tan dung index, tra ve flat
     *      [date, count] cho moi ngay co activity. Service merge voi day list de
     *      fill 0 cho ngay khong co scan.
     *
     * Return Object[]{LocalDate, Long}.
     *
     * NOTE: CAST(... AS LocalDate) la JPQL extension cua Hibernate 6 — voi PostgreSQL
     *       Hibernate dich sang CAST(col AS date) ANSI-standard, hoat dong native.
     */
    // ──────────────── [WEB ADMIN] Scan history paginated ────────────────

    /**
     * Paginated scan history với filter linh hoạt (admin scan-history page).
     *
     * <p>WHY native count + JOIN FETCH conflict: Spring Data tự sinh count query
     * cho Page<T> sẽ KHÔNG dùng JOIN FETCH (count query không quan tâm relations),
     * nên đây dùng `countQuery` annotation rời để Hibernate khỏi warning.</p>
     *
     * <p>WHY param nullable kiểu `(:foo IS NULL OR ...)`: cho phép FE truyền
     * staffId=null hoặc passType=null để bỏ filter — tránh phải sinh nhiều
     * variant query khác nhau theo combination.</p>
     *
     * @param partnerId  partner đang xem (tự thấy + 1 tầng con)
     * @param fromDate   ngày local lower bound (inclusive, theo scannedDate)
     * @param toDate     ngày local upper bound (inclusive, theo scannedDate)
     * @param staffId    optional — filter theo staff thực hiện scan
     * @param passType   optional — 1=Entry, 2=Day, 3=Session
     */
    @EntityGraph(attributePaths = {"moovPassKey", "moovPassKey.student",
            "moovPassKey.classEntity", "staff", "staff.user", "partner"})
    @Query(value = """
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.scannedDate BETWEEN :fromDate AND :toDate
              AND (:staffId IS NULL OR s.staffId = :staffId)
              AND (:passType IS NULL OR s.moovPassKey.passType = :passType)
            ORDER BY s.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.scannedDate BETWEEN :fromDate AND :toDate
              AND (:staffId IS NULL OR s.staffId = :staffId)
              AND (:passType IS NULL OR s.moovPassKey.passType = :passType)
            """)
    Page<MoovPassScanLog> findScanHistory(
            @Param("partnerId") Integer partnerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("staffId") Integer staffId,
            @Param("passType") Integer passType,
            Pageable pageable);

    // ──────────────── [APP] Scan dashboard aggregates ────────────────

    /**
     * Trang lượt quét mới nhất cho dashboard (thường 50 dòng). WHY: trước đây nạp MỌI lượt quét
     * trong khoảng (30 ngày) rồi {@code .limit(50)} bằng Java, và {@code moovPassKey.student} lazy
     * từng dòng (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12). {@code id DESC} phá hoà createdAt.
     */
    @EntityGraph(attributePaths = {"moovPassKey", "moovPassKey.student", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<MoovPassScanLog> findLatestByPartnerIdAndDateRange(@Param("partnerId") Integer partnerId,
                                                            @Param("fromDate") LocalDate fromDate,
                                                            @Param("toDate") LocalDate toDate,
                                                            org.springframework.data.domain.Pageable pageable);

    /** Như {@link #findLatestByPartnerIdAndDateRange}, lọc thêm theo nhân viên quét. */
    @EntityGraph(attributePaths = {"moovPassKey", "moovPassKey.student", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.staffId = :staffId
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<MoovPassScanLog> findLatestByPartnerAndStaffAndDateRange(@Param("partnerId") Integer partnerId,
                                                                  @Param("staffId") Integer staffId,
                                                                  @Param("fromDate") LocalDate fromDate,
                                                                  @Param("toDate") LocalDate toDate,
                                                                  org.springframework.data.domain.Pageable pageable);

    /**
     * WHY: Filter scan-list theo partner + (optional) staff. Dùng cho mobile dashboard
     * khi staff chọn "View my scans" — bộ dữ liệu nhỏ (limit ở service layer).
     */
    @EntityGraph(attributePaths = {"moovPassKey", "staff", "staff.user"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.staffId = :staffId
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerAndStaffAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("staffId") Integer staffId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    /** WHY: Cần con số tổng quét (totalScanned) → COUNT ở DB, không load entity. */
    @Query("""
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            """)
    long countByPartnerAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.staffId = :staffId
              AND s.scannedDate BETWEEN :fromDate AND :toDate
            """)
    long countByPartnerAndStaffAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("staffId") Integer staffId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    // WHY GROUP BY s.scannedDate (LocalDate column) thay vi CAST(createdAt AS LocalDate):
    //   scannedDate da la ngay LOCAL business day (theo zone partner). CAST createdAt
    //   gom theo ngay UTC → bucket bieu do lech ngay o moi market non-UTC.
    @Query("SELECT s.scannedDate AS day, " +
           "COUNT(DISTINCT s.moovPassKeyId) AS cnt " +
           "FROM MoovPassScanLog s " +
           "WHERE (s.partnerId = :partnerId " +
           "       OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)) " +
           "  AND s.scannedDate BETWEEN :fromDate AND :toDate " +
           "GROUP BY s.scannedDate")
    List<Object[]> countDistinctKeysGroupedByDay(
            @Param("partnerId") Integer partnerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    /** Variant filter theo staffId — dung khi dashboard pick 1 staff. */
    @Query("SELECT s.scannedDate AS day, " +
           "COUNT(DISTINCT s.moovPassKeyId) AS cnt " +
           "FROM MoovPassScanLog s " +
           "WHERE s.partnerId IN :partnerIds AND s.staffId = :staffId " +
           "  AND s.scannedDate BETWEEN :fromDate AND :toDate " +
           "GROUP BY s.scannedDate")
    List<Object[]> countDistinctKeysGroupedByDayForStaff(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("staffId") Integer staffId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
