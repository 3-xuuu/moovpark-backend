package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PhysicalContractUpload;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PhysicalContractUploadRepository extends JpaRepository<PhysicalContractUpload, Integer> {
    Optional<PhysicalContractUpload> findByInvestmentId(Integer investmentId);
}
