package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvestmentStageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvestmentStageLogRepository extends JpaRepository<InvestmentStageLog, Integer> {
    List<InvestmentStageLog> findByInvestmentJourneyId(Integer journeyId);
}
