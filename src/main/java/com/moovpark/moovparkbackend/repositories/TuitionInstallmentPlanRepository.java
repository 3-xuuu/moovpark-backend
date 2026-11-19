package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionInstallmentPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TuitionInstallmentPlanRepository extends JpaRepository<TuitionInstallmentPlan, Long> {
    Optional<TuitionInstallmentPlan> findByChargeId(Integer chargeId);
}
