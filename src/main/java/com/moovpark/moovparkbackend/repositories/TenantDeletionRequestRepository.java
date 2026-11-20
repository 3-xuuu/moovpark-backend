package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TenantDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TenantDeletionRequestRepository extends JpaRepository<TenantDeletionRequest, Long> {
    Optional<TenantDeletionRequest> findFirstByRootTenantIdAndStatusOrderByRequestedAtDesc(Integer rootTenantId, String status);
    List<TenantDeletionRequest> findByStatusOrderByRequestedAtAsc(String status);
    List<TenantDeletionRequest> findByRootTenantIdOrderByRequestedAtDesc(Integer rootTenantId);
}
