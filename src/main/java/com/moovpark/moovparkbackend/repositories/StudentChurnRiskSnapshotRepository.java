package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.StudentChurnRiskSnapshot;
import com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface StudentChurnRiskSnapshotRepository extends JpaRepository<StudentChurnRiskSnapshot, Integer> {

    long countByRootTenantIdAndAssessmentWeek(Integer rootTenantId, LocalDate assessmentWeek);

    boolean existsByRootTenantIdAndStudentIdAndAssessmentWeek(
            Integer rootTenantId, Integer studentId, LocalDate assessmentWeek);

    Optional<StudentChurnRiskSnapshot> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM StudentChurnRiskSnapshot s WHERE s.id = :id AND s.rootTenantId = :rootId")
    Optional<StudentChurnRiskSnapshot> lockByIdAndRootTenantId(
            @Param("id") Integer id, @Param("rootId") Integer rootId);

    @Query("""
            SELECT s FROM StudentChurnRiskSnapshot s
            WHERE s.rootTenantId = :rootId
              AND (:branchId IS NULL OR s.branchId = :branchId)
              AND (:status IS NULL OR s.status = :status)
              AND (:level IS NULL OR s.level = :level)
              AND s.status <> com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.GENERATING
            """)
    Page<StudentChurnRiskSnapshot> findVisible(
            @Param("rootId") Integer rootId,
            @Param("branchId") Integer branchId,
            @Param("status") ChurnRiskHandlingStatus status,
            @Param("level") String level,
            Pageable pageable);

    @Query("""
            SELECT COUNT(s) AS totalSnapshots,
                   COALESCE(SUM(CASE WHEN s.status = com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.OPEN THEN 1 ELSE 0 END), 0) AS openCount,
                   COALESCE(SUM(CASE WHEN s.status = com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.OPEN AND s.level = 'HIGH' THEN 1 ELSE 0 END), 0) AS highOpenCount,
                   COALESCE(SUM(CASE WHEN s.contactedAt IS NOT NULL THEN 1 ELSE 0 END), 0) AS contactedCount,
                   COALESCE(SUM(CASE WHEN s.status = com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.RESOLVED THEN 1 ELSE 0 END), 0) AS resolvedCount
            FROM StudentChurnRiskSnapshot s
            WHERE s.rootTenantId = :rootId
              AND (:branchId IS NULL OR s.branchId = :branchId)
              AND s.status <> com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.GENERATING
            """)
    VisibleSummaryProjection summarizeVisible(@Param("rootId") Integer rootId, @Param("branchId") Integer branchId);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN s.retainedAfter60Days IS NOT NULL AND s.contactedAt IS NOT NULL THEN 1 ELSE 0 END), 0) AS contactedEvaluated,
                   COALESCE(SUM(CASE WHEN s.retainedAfter60Days = true AND s.contactedAt IS NOT NULL THEN 1 ELSE 0 END), 0) AS contactedRetained,
                   COALESCE(SUM(CASE WHEN s.retainedAfter60Days IS NOT NULL AND s.contactedAt IS NULL THEN 1 ELSE 0 END), 0) AS notContactedEvaluated,
                   COALESCE(SUM(CASE WHEN s.retainedAfter60Days = true AND s.contactedAt IS NULL THEN 1 ELSE 0 END), 0) AS notContactedRetained
            FROM StudentChurnRiskSnapshot s
            WHERE s.rootTenantId = :rootId
              AND (:branchId IS NULL OR s.branchId = :branchId)
            """)
    OutcomeSummaryProjection summarizeOutcomes(@Param("rootId") Integer rootId, @Param("branchId") Integer branchId);

    @Query("""
            SELECT COUNT(s) FROM StudentChurnRiskSnapshot s
            WHERE s.rootTenantId = :rootId
              AND (:branchId IS NULL OR s.branchId = :branchId)
              AND s.assessedAt <= :cutoff
              AND s.retainedAfter60Days IS NULL
              AND s.status <> com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.GENERATING
            """)
    long countPendingOutcomes(@Param("rootId") Integer rootId,
                              @Param("branchId") Integer branchId,
                              @Param("cutoff") LocalDate cutoff);

    @Query("""
            SELECT s FROM StudentChurnRiskSnapshot s
            WHERE s.assessedAt <= :cutoff
              AND s.retainedAfter60Days IS NULL
              AND s.status <> com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.GENERATING
            ORDER BY s.id
            """)
    List<StudentChurnRiskSnapshot> findOutcomeCandidates(
            @Param("cutoff") LocalDate cutoff, Pageable pageable);

    interface VisibleSummaryProjection {
        Long getTotalSnapshots();
        Long getOpenCount();
        Long getHighOpenCount();
        Long getContactedCount();
        Long getResolvedCount();
    }

    interface OutcomeSummaryProjection {
        Long getContactedEvaluated();
        Long getContactedRetained();
        Long getNotContactedEvaluated();
        Long getNotContactedRetained();
    }
}
