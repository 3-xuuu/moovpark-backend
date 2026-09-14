package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MigrationMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MigrationMappingRepository extends JpaRepository<MigrationMapping, Long> {
    Optional<MigrationMapping> findByRootPartnerIdAndHeaderFingerprint(Integer rootPartnerId, String headerFingerprint);
}
