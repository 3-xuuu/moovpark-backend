package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvestmentDocumentAcceptance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvestmentDocumentAcceptanceRepository extends JpaRepository<InvestmentDocumentAcceptance, Integer> {
    List<InvestmentDocumentAcceptance> findByInvestmentId(Integer investmentId);
    Optional<InvestmentDocumentAcceptance> findByInvestmentIdAndDocumentCodeIgnoreCase(Integer investmentId, String documentCode);
}
