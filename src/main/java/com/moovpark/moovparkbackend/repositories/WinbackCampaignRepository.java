package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.WinbackCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WinbackCampaignRepository extends JpaRepository<WinbackCampaign, Integer> {
    List<WinbackCampaign> findByRootTenantIdOrderByCreatedAtDesc(Integer rootTenantId);
}
