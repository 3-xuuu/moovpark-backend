package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.InvestmentPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvestmentPaymentRepository extends JpaRepository<InvestmentPayment, Long> {
    List<InvestmentPayment> findByInvestmentIdOrderByCreatedAtDesc(Integer investmentId);
}
