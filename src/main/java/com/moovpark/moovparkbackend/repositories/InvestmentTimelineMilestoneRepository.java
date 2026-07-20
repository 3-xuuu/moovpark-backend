package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvestmentTimelineMilestone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvestmentTimelineMilestoneRepository extends JpaRepository<InvestmentTimelineMilestone, Long> {
    List<InvestmentTimelineMilestone> findByInvestmentIdOrderBySortOrder(Integer investmentId);
}
