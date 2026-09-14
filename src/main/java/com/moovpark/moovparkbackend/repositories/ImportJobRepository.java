package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ImportJob;
import com.moovpark.moovparkbackend.models.enums.ImportJobKind;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ImportJobRepository extends JpaRepository<ImportJob, Long> {
    List<ImportJob> findByRootPartnerIdOrderByCreatedAtDesc(Integer rootPartnerId, Pageable pageable);
    List<ImportJob> findByRootPartnerIdAndKindOrderByCreatedAtDesc(Integer rootPartnerId, ImportJobKind kind, Pageable pageable);
}
