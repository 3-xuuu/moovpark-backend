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

    /** Root xem kỳ của mình + kỳ các chi nhánh tự chạy lương (P4.10). */
    List<PayrollPeriod> findByPartnerIdInOrderByPeriodDesc(java.util.Collection<Integer> partnerIds);

    long countByPartnerIdInAndStatus(java.util.Collection<Integer> partnerIds,
                                     com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus status);
}
