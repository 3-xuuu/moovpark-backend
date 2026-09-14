package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MigrationRowRepository extends JpaRepository<MigrationRow, Long> {

    Page<MigrationRow> findByJobIdAndPhaseOrderByIdAsc(Long jobId, MigrationRow.Phase phase, Pageable pageable);

    Page<MigrationRow> findByJobIdAndPhaseAndStatusOrderByIdAsc(Long jobId, MigrationRow.Phase phase,
                                                                MigrationRow.Status status, Pageable pageable);

    List<MigrationRow> findByJobIdAndPhaseOrderByIdAsc(Long jobId, MigrationRow.Phase phase);

    /** Bản ghi ĐÃ TẠO trong pha COMMIT, mới nhất trước → rollback đi ngược thứ tự tạo. */
    List<MigrationRow> findByJobIdAndPhaseAndStatusAndTargetIdIsNotNullOrderByIdDesc(
            Long jobId, MigrationRow.Phase phase, MigrationRow.Status status);

    @Modifying
    @Query("DELETE FROM MigrationRow r WHERE r.jobId = :jobId AND r.phase = :phase")
    int deleteByJobIdAndPhase(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase);

    @Query("SELECT r.entityType, r.status, COUNT(r) FROM MigrationRow r WHERE r.jobId = :jobId AND r.phase = :phase GROUP BY r.entityType, r.status")
    List<Object[]> countByEntityAndStatus(@Param("jobId") Long jobId, @Param("phase") MigrationRow.Phase phase);
}
