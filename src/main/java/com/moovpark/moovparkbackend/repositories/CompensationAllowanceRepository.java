package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CompensationAllowance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface CompensationAllowanceRepository extends JpaRepository<CompensationAllowance, Integer> {

    List<CompensationAllowance> findByCompensationIdOrderByIdAsc(Integer compensationId);

    List<CompensationAllowance> findByCompensationIdInOrderByIdAsc(Collection<Integer> compensationIds);
}
