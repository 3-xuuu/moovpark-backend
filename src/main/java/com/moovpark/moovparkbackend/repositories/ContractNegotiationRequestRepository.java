package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.ContractNegotiationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContractNegotiationRequestRepository extends JpaRepository<ContractNegotiationRequest, Integer> {
    List<ContractNegotiationRequest> findByInvestmentId(Integer investmentId);
}
