package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.CrmStageEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CrmStageEventRepository extends JpaRepository<CrmStageEvent, Integer> {

    List<CrmStageEvent> findByContactIdOrderByCreatedAtDesc(Integer contactId);
}
