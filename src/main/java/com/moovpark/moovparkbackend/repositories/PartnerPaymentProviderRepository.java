package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PartnerPaymentProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PartnerPaymentProviderRepository extends JpaRepository<PartnerPaymentProvider, Integer> {
    Optional<PartnerPaymentProvider> findByPartnerId(Integer partnerId);
    void deleteByPartnerId(Integer partnerId);
}
