package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AcademicPolicy;
import com.moovpark.moovparkbackend.models.enums.AcademicPolicyScope;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AcademicPolicyRepository extends JpaRepository<AcademicPolicy, Integer> {
    List<AcademicPolicy> findByRootTenantIdOrderByScopeAscScopeIdAscVersionDesc(Integer rootTenantId);
    Optional<AcademicPolicy> findFirstByRootTenantIdAndScopeAndScopeIdAndStatusOrderByVersionDesc(
            Integer rootTenantId, AcademicPolicyScope scope, Integer scopeId, FrameworkStatus status);
    Optional<AcademicPolicy> findFirstByLineageIdOrderByVersionDesc(UUID lineageId);
}
