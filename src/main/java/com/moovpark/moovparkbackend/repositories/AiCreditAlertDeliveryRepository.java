package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.AiCreditAlertDelivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

public interface AiCreditAlertDeliveryRepository extends JpaRepository<AiCreditAlertDelivery, Integer> {
    boolean existsByRootPartnerIdAndPeriodStartAndThresholdPercent(
            Integer rootPartnerId, LocalDate periodStart, Integer thresholdPercent);
}
