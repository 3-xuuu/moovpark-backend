package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PortalSupportRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PortalSupportRequestRepository extends JpaRepository<PortalSupportRequest, Integer> {
    List<PortalSupportRequest> findByEmailOrderByCreatedAtDesc(String email);
    List<PortalSupportRequest> findTop200ByOrderByCreatedAtDesc();
}
