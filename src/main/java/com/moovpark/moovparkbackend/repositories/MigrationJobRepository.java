package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationJob;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MigrationJobRepository extends JpaRepository<MigrationJob, Long> {
    List<MigrationJob> findByRootPartnerIdOrderByCreatedAtDesc(Integer rootPartnerId, Pageable pageable);
    Optional<MigrationJob> findByIdAndRootPartnerId(Long id, Integer rootPartnerId);
    boolean existsByRootPartnerIdAndStatus(Integer rootPartnerId, MigrationJob.Status status);
    List<MigrationJob> findByStoragePathIsNotNullAndCreatedAtBefore(LocalDateTime before);
}
