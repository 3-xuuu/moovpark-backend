package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.LeadStageEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeadStageEventRepository extends JpaRepository<LeadStageEvent, Integer> {

    List<LeadStageEvent> findByLeadIdOrderByCreatedAtAsc(Integer leadId);

    /** Sự kiện của nhiều lead — tính response-time (NEW→CONTACTED) hàng loạt cho KPI. */
    List<LeadStageEvent> findByLeadIdIn(List<Integer> leadIds);

    /** Số hành động chuyển stage do 1 staff thực hiện — chỉ số hoạt động. */
    long countByActorStaffId(Integer actorStaffId);
}
