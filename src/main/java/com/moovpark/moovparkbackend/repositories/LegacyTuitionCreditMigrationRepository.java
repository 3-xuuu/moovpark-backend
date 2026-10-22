package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LegacyTuitionCreditMigration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegacyTuitionCreditMigrationRepository extends JpaRepository<LegacyTuitionCreditMigration, Integer> {}
