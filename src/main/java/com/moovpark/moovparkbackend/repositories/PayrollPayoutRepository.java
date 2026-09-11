package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PayrollPayout;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollPayoutRepository extends JpaRepository<PayrollPayout, Integer> {
    List<PayrollPayout> findByPeriodId(Integer periodId);
    Optional<PayrollPayout> findByPeriodIdAndSubjectTypeAndStaffId(Integer periodId, PayrollSubjectType subjectType, Integer staffId);
}
