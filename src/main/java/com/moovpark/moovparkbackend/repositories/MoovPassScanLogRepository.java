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

@Repository
public interface MoovPassScanLogRepository extends JpaRepository<MoovPassScanLog, Integer> {

    // WHY: Quy về PartnerId duy nhất (Aggregate Root).
    boolean existsByMoovPassKeyIdAndPartnerIdAndScannedDate(
            Integer moovPassKeyId, Integer partnerId, LocalDate scannedDate);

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
}
