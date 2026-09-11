package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollDeductionRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollDeductionRuleRepository extends JpaRepository<PayrollDeductionRule, Integer> {
    List<PayrollDeductionRule> findByPartnerIdOrderByIdAsc(Integer partnerId);
    List<PayrollDeductionRule> findByPartnerIdAndIsActiveTrueOrderByIdAsc(Integer partnerId);
    Optional<PayrollDeductionRule> findByIdAndPartnerId(Integer id, Integer partnerId);
}
