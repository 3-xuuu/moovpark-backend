package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MasterFranchise;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MasterFranchiseRepository extends JpaRepository<MasterFranchise, Long> {
    List<MasterFranchise> findAllByOrderByCreatedAtDesc();
    List<MasterFranchise> findAllByInvestmentId(Integer investmentId);
    boolean existsByInvestmentIdAndStatus(Integer investmentId, String status);
    boolean existsByCountryAndProvinceKeyAndStatus(String country, String provinceKey, String status);
    List<MasterFranchise> findAllByCountryAndProvinceKey(String country, String provinceKey);
}
