package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PeriodType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PeriodTypeRepository extends JpaRepository<PeriodType, Integer> {

    List<PeriodType> findByRootTenantIdOrderBySortOrderAscIdAsc(Integer rootTenantId);

    Optional<PeriodType> findByIdAndRootTenantId(Integer id, Integer rootTenantId);

    Optional<PeriodType> findByRootTenantIdAndCode(Integer rootTenantId, String code);

    boolean existsByRootTenantIdAndCode(Integer rootTenantId, String code);
}
