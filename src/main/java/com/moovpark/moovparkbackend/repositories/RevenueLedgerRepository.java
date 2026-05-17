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

    /**
     * WHY: Idempotent guard — check entry goc da ton tai chua truoc khi insert
     * (vd: replay confirmInvoice). 1 registration co the co toi da 2 entry:
     * REGISTRATION_FEE + REGISTRATION_REVERSAL — phai phan biet bang sourceType.
     */
    boolean existsBySourceTypeAndSourceRefId(RevenueSourceType sourceType, Integer sourceRefId);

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
            GROUP BY r.sourceType
            """)
    List<Object[]> breakdownComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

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
            GROUP BY r.sourceType
            """)
    List<Object[]> breakdownZone(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /**
     * Daily trend cho Complex — group by date (DATE(occurred_at)).
     * <p>
     * WHY truncate occurred_at sang DATE thay vi LocalDateTime:
     *   - Bieu do dashboard plot theo NGAY, khong phai theo giay.
     *   - SQL Server CAST(occurred_at AS DATE) dung index neu order luu lai dung.
     *
     * Projection: [date, sumComplexNet].
     */
    @Query(value = """
            SELECT CAST(occurred_at AS DATE) AS day,
                   COALESCE(SUM(complex_net), 0) AS net
            FROM revenue_ledger
            WHERE complex_id = :complexId
              AND occurred_at BETWEEN :from AND :to
            GROUP BY CAST(occurred_at AS DATE)
            ORDER BY day ASC
            """, nativeQuery = true)
    List<Object[]> dailyTrendComplex(
            @Param("complexId") Integer complexId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    /** Daily trend cho Zone — projection: [date, sumZoneNet]. */
    @Query(value = """
            SELECT CAST(occurred_at AS DATE) AS day,
                   COALESCE(SUM(zone_net), 0) AS net
            FROM revenue_ledger
            WHERE zone_id = :zoneId
              AND occurred_at BETWEEN :from AND :to
            GROUP BY CAST(occurred_at AS DATE)
            ORDER BY day ASC
            """, nativeQuery = true)
    List<Object[]> dailyTrendZone(
            @Param("zoneId") Integer zoneId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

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
}
