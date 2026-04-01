package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassScanLog;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository MoovPassScanLog — phục vụ Dashboard và phát hiện duplicate scan.
 *
 * WHY unique check tại DB: unique constraint (moovPassKeyId, centerId, scannedDate)
 * đã setup ở entity → repository chỉ cần existsBy để kiểm tra trước khi insert.
 */
@Repository
public interface MoovPassScanLogRepository extends JpaRepository<MoovPassScanLog, Integer> {

    // Kiểm tra duplicate: đã quét key này tại center này hôm nay chưa?
    boolean existsByMoovPassKeyIdAndCenterIdAndScannedDate(
            Integer moovPassKeyId, Integer centerId, LocalDate scannedDate);

    // LINQ: MoovPassScanLogs.Where(tsl => tsl.PartnerId == partnerId && tsl.ScannedAt >= from && tsl.ScannedAt <= to)
    @EntityGraph(attributePaths = {"moovPassKey", "staff"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.partnerId = :partnerId
              AND s.scannedAt BETWEEN :from AND :to
            ORDER BY s.scannedAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdAndDateRange(
            @Param("partnerId") Integer partnerId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    // LINQ: Center scope — lấy logs của tất cả partner trong center
    @EntityGraph(attributePaths = {"moovPassKey", "staff"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.partnerId IN :partnerIds
              AND s.scannedAt BETWEEN :from AND :to
            ORDER BY s.scannedAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdsAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    // LINQ: filter thêm theo staffId
    @EntityGraph(attributePaths = {"moovPassKey", "staff"})
    @Query("""
            SELECT s FROM MoovPassScanLog s
            WHERE s.partnerId IN :partnerIds
              AND s.staffId = :staffId
              AND s.scannedAt BETWEEN :from AND :to
            ORDER BY s.scannedAt DESC
            """)
    List<MoovPassScanLog> findByPartnerIdsAndStaffIdAndDateRange(
            @Param("partnerIds") List<Integer> partnerIds,
            @Param("staffId") Integer staffId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Query("SELECT s FROM MoovPassScanLog s " +
            "LEFT JOIN FETCH s.partnerMoovPass " +
            "JOIN FETCH s.moovPassKey " +
            "WHERE s.staffId = :staffId " +
            "AND s.scannedAt >= :startOfDay AND s.scannedAt < :startOfTomorrow " +
            "ORDER BY s.scannedAt DESC")
    List<MoovPassScanLog> findTodayLogsByStaffId(
            @Param("staffId") Integer staffId,
            @Param("startOfDay") LocalDateTime startOfDay,
            @Param("startOfTomorrow") LocalDateTime startOfTomorrow
    );

    long countByStaffIdAndScannedAtBetween(Integer staffId, LocalDateTime startOfDay, LocalDateTime startOfTomorrow);

    long countByStaffId(Integer staffId);
}
