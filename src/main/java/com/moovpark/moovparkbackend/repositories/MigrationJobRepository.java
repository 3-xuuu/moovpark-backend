package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MigrationJobRepository extends JpaRepository<MigrationJob, Long> {
    List<MigrationJob> findByRootPartnerIdOrderByCreatedAtDesc(Integer rootPartnerId, Pageable pageable);
    Page<MigrationJob> findAllByRootPartnerIdOrderByCreatedAtDesc(Integer rootPartnerId, Pageable pageable);
    Page<MigrationJob> findAllByRootPartnerIdAndStatusOrderByCreatedAtDesc(Integer rootPartnerId, MigrationJob.Status status, Pageable pageable);
    Optional<MigrationJob> findByIdAndRootPartnerId(Long id, Integer rootPartnerId);
    boolean existsByRootPartnerIdAndStatus(Integer rootPartnerId, MigrationJob.Status status);
    List<MigrationJob> findByStoragePathIsNotNullAndCreatedAtBefore(LocalDateTime before);

    @Query("SELECT j FROM MigrationJob j WHERE j.status = :status AND (j.heartbeatAt IS NULL OR j.heartbeatAt < :cutoff)")
    List<MigrationJob> findStaleRunning(@Param("status") MigrationJob.Status status,
                                        @Param("cutoff") LocalDateTime cutoff);
}
