package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PayrollAuditRepository extends JpaRepository<PayrollAudit, Integer> {
    List<PayrollAudit> findTop200ByPeriodIdOrderByIdDesc(Integer periodId);
}
