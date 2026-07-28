package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoyaltyPeriodRepository extends JpaRepository<RoyaltyPeriod, Long> {

    Optional<RoyaltyPeriod> findByPartnerIdAndPeriod(Integer partnerId, String period);

    List<RoyaltyPeriod> findAllByOrderByPeriodDescCreatedAtDesc();

    List<RoyaltyPeriod> findAllByPartnerIdOrderByPeriodDesc(Integer partnerId);

    List<RoyaltyPeriod> findAllByStatusOrderByPeriodDesc(RoyaltyPeriodStatus status);
}
