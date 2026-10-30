package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmCampaign;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmCampaignRepository extends JpaRepository<CrmCampaign, Integer> {

    List<CrmCampaign> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
