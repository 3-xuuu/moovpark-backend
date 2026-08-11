package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollPeriodRepository extends JpaRepository<PayrollPeriod, Integer> {

    Optional<PayrollPeriod> findByPartnerIdAndPeriod(Integer partnerId, LocalDate period);

    List<PayrollPeriod> findByPartnerIdOrderByPeriodDesc(Integer partnerId);
}
