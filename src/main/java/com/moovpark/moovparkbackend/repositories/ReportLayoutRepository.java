package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ReportLayout;
import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import com.moovpark.moovparkbackend.models.enums.ReportLayoutScope;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportLayoutRepository extends JpaRepository<ReportLayout, Integer> {
    List<ReportLayout> findByRootTenantIdOrderByLineageIdAscVersionDesc(Integer rootTenantId);

    Optional<ReportLayout> findFirstByRootTenantIdAndStatus(Integer rootTenantId, FrameworkStatus status);

    Optional<ReportLayout> findFirstByRootTenantIdAndScopeAndScopeIdAndStatus(Integer rootTenantId, ReportLayoutScope scope,
                                                                               Integer scopeId, FrameworkStatus status);

    Optional<ReportLayout> findFirstByLineageIdOrderByVersionDesc(UUID lineageId);
}
