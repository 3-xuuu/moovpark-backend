package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PartnerBankInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PartnerBankInfoRepository extends JpaRepository<PartnerBankInfo, Integer> {

    List<PartnerBankInfo> findByPartnerId(Integer partnerId);

    Optional<PartnerBankInfo> findByPartnerIdAndIsActiveTrue(Integer partnerId);
}
