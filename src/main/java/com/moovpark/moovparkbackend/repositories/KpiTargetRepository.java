package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface KpiTargetRepository extends JpaRepository<KpiTarget, Integer> {

    List<KpiTarget> findByPartnerIdAndPeriod(Integer partnerId, LocalDate period);

    List<KpiTarget> findByStaffIdAndPeriod(Integer staffId, LocalDate period);

    Optional<KpiTarget> findByPartnerIdAndStaffIdAndPeriodAndMetric(
            Integer partnerId, Integer staffId, LocalDate period, KpiMetric metric);
}
