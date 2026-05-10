package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvestmentJourney;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface InvestmentJourneyRepository extends JpaRepository<InvestmentJourney, Integer> {
    Optional<InvestmentJourney> findByInvestmentId(Integer investmentId);
}
