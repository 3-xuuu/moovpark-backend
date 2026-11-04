package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmSequenceStepRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CrmSequenceStepRunRepository extends JpaRepository<CrmSequenceStepRun, Long> {

    Optional<CrmSequenceStepRun> findByEnrollmentIdAndStepNo(Long enrollmentId, Integer stepNo);
}
