package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmDealStageEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmDealStageEventRepository extends JpaRepository<CrmDealStageEvent, Long> {

    List<CrmDealStageEvent> findByDealIdOrderByCreatedAtDesc(Integer dealId);
}
