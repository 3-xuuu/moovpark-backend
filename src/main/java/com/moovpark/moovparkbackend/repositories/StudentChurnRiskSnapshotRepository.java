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
import java.util.Optional;

public interface StudentChurnRiskSnapshotRepository extends JpaRepository<StudentChurnRiskSnapshot, Integer> {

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
              AND s.status <> com.moovpark.moovparkbackend.models.enums.ChurnRiskHandlingStatus.GENERATING
            """)
    Page<StudentChurnRiskSnapshot> findVisible(
            @Param("rootId") Integer rootId,
            @Param("branchId") Integer branchId,
            @Param("status") ChurnRiskHandlingStatus status,
            Pageable pageable);
}
