package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TuitionInstallmentPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TuitionInstallmentPeriodRepository extends JpaRepository<TuitionInstallmentPeriod, Long> {
    List<TuitionInstallmentPeriod> findByPlanIdOrderBySeqAsc(Long planId);
}
