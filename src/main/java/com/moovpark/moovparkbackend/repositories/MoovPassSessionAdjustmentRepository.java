package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MoovPassSessionAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MoovPassSessionAdjustmentRepository extends JpaRepository<MoovPassSessionAdjustment, Integer> {
}
