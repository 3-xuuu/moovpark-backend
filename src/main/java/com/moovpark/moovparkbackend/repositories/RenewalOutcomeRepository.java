package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RenewalOutcome;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RenewalOutcomeRepository extends JpaRepository<RenewalOutcome, Integer> {
    Optional<RenewalOutcome> findByStudentIdAndFromClassId(Integer studentId, Integer fromClassId);

    List<RenewalOutcome> findByFromClassId(Integer fromClassId);
}
