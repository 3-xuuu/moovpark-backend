package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SafetyPillar;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SafetyPillarRepository extends JpaRepository<SafetyPillar, Integer> {
    List<SafetyPillar> findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(Integer partnerId, Boolean isActive);
    List<SafetyPillar> findByPartnerIdOrderByDisplayOrderAsc(Integer partnerId);
}
