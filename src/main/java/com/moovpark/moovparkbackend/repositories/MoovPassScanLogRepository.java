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
              AND s.createdAt BETWEEN :from AND :to
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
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
              AND s.createdAt BETWEEN :from AND :to
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdsAndStaffIdAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("staffId") Integer staffId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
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

    long countByStaffId(Integer staffId);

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
     * NOTE: CAST(... AS LocalDate) la JPQL extension cua Hibernate 6 — work voi MSSQL
     *       qua function CAST hoac CONVERT. Neu loi compatibility, fallback sang
     *       native query bang @Query(nativeQuery=true).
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
     * @param from       lower bound (inclusive)
     * @param to         upper bound (inclusive)
     * @param staffId    optional — filter theo staff thực hiện scan
     * @param passType   optional — 1=Entry, 2=Day, 3=Session
     */
    @EntityGraph(attributePaths = {"moovPassKey", "moovPassKey.student",
            "moovPassKey.classEntity", "staff", "staff.user", "partner"})
    @Query(value = """
            SELECT s FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.createdAt BETWEEN :from AND :to
              AND (:staffId IS NULL OR s.staffId = :staffId)
              AND (:passType IS NULL OR s.moovPassKey.passType = :passType)
            ORDER BY s.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.createdAt BETWEEN :from AND :to
              AND (:staffId IS NULL OR s.staffId = :staffId)
              AND (:passType IS NULL OR s.moovPassKey.passType = :passType)
            """)
    Page<MoovPassScanLog> findScanHistory(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("staffId") Integer staffId,
            @Param("passType") Integer passType,
            Pageable pageable);

    // ──────────────── [APP] Scan dashboard aggregates ────────────────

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
              AND s.createdAt BETWEEN :from AND :to
            ORDER BY s.createdAt DESC
            """)
    List<MoovPassScanLog> findByPartnerAndStaffAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("staffId") Integer staffId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /** WHY: Cần con số tổng quét (totalScanned) → COUNT ở DB, không load entity. */
    @Query("""
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.createdAt BETWEEN :from AND :to
            """)
    long countByPartnerAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Query("""
            SELECT COUNT(s) FROM MoovPassScanLog s
            WHERE (s.partnerId = :partnerId
                   OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId))
              AND s.staffId = :staffId
              AND s.createdAt BETWEEN :from AND :to
            """)
    long countByPartnerAndStaffAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("staffId") Integer staffId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Query("SELECT CAST(s.createdAt AS LocalDate) AS day, " +
           "COUNT(DISTINCT s.moovPassKeyId) AS cnt " +
           "FROM MoovPassScanLog s " +
           "WHERE (s.partnerId = :partnerId " +
           "       OR s.partnerId IN (SELECT p.id FROM Partner p WHERE p.parentId = :partnerId)) " +
           "  AND s.createdAt BETWEEN :from AND :to " +
           "GROUP BY CAST(s.createdAt AS LocalDate)")
    List<Object[]> countDistinctKeysGroupedByDay(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /** Variant filter theo staffId — dung khi dashboard pick 1 staff. */
    @Query("SELECT CAST(s.createdAt AS LocalDate) AS day, " +
           "COUNT(DISTINCT s.moovPassKeyId) AS cnt " +
           "FROM MoovPassScanLog s " +
           "WHERE s.partnerId IN :partnerIds AND s.staffId = :staffId " +
           "  AND s.createdAt BETWEEN :from AND :to " +
           "GROUP BY CAST(s.createdAt AS LocalDate)")
    List<Object[]> countDistinctKeysGroupedByDayForStaff(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("staffId") Integer staffId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );
}
