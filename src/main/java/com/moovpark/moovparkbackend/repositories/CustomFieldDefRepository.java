package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CustomFieldDef;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomFieldDefRepository extends JpaRepository<CustomFieldDef, Integer> {
    List<CustomFieldDef> findByRootTenantIdAndScopeOrderBySortOrderAscIdAsc(Integer rootTenantId, String scope);

    List<CustomFieldDef> findByRootTenantIdAndScopeAndActiveTrueOrderBySortOrderAscIdAsc(Integer rootTenantId, String scope);

    Optional<CustomFieldDef> findByRootTenantIdAndScopeAndCode(Integer rootTenantId, String scope, String code);
}
