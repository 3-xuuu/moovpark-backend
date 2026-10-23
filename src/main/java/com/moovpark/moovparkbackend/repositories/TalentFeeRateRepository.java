package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.TalentFeeRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TalentFeeRateRepository extends JpaRepository<TalentFeeRate, Integer> {

    Optional<TalentFeeRate> findByPartnerIdIsNull();

    Optional<TalentFeeRate> findByPartnerId(Integer partnerId);

    List<TalentFeeRate> findByPartnerIdIsNotNullOrderByPartnerIdAsc();
}
