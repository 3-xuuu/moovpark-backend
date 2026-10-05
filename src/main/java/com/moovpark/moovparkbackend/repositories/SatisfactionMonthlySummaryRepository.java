package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SatisfactionMonthlySummary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface SatisfactionMonthlySummaryRepository extends JpaRepository<SatisfactionMonthlySummary, Integer> {
    @Query(value = "SELECT pg_advisory_xact_lock(:lockKey)", nativeQuery = true)
    Object lock(long lockKey);
    Optional<SatisfactionMonthlySummary> findByRootTenantIdAndBranchIdAndSummaryMonth(Integer rootId, Integer branchId, LocalDate month);
    Optional<SatisfactionMonthlySummary> findByRootTenantIdAndBranchIdIsNullAndSummaryMonth(Integer rootId, LocalDate month);
}
