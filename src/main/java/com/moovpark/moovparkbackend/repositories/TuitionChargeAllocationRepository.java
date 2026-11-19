package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionChargeAllocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TuitionChargeAllocationRepository extends JpaRepository<TuitionChargeAllocation, Long> {
    Optional<TuitionChargeAllocation> findByChargeIdAndIdempotencyKey(Integer chargeId, String idempotencyKey);

    boolean existsByChargeId(Integer chargeId);

    List<TuitionChargeAllocation> findByChargeIdOrderById(Integer chargeId);

    @Query("SELECT COALESCE(SUM(a.amount), 0) FROM TuitionChargeAllocation a WHERE a.chargeId = :chargeId")
    BigDecimal allocatedAmount(@Param("chargeId") Integer chargeId);
}
