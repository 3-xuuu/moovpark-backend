package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmSequenceStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CrmSequenceStepRepository extends JpaRepository<CrmSequenceStep, Integer> {

    List<CrmSequenceStep> findBySequenceIdOrderByStepNoAsc(Integer sequenceId);

    Optional<CrmSequenceStep> findBySequenceIdAndStepNo(Integer sequenceId, Integer stepNo);

    long countBySequenceId(Integer sequenceId);

    void deleteBySequenceId(Integer sequenceId);
}
