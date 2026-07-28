package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RoyaltyAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoyaltyAdjustmentRepository extends JpaRepository<RoyaltyAdjustment, Long> {

    List<RoyaltyAdjustment> findAllByPeriodIdOrderByCreatedAtDesc(Long periodId);
}
