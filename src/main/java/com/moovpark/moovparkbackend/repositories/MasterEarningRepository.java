package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MasterEarning;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MasterEarningRepository extends JpaRepository<MasterEarning, Long> {
    List<MasterEarning> findAllByMasterIdOrderByCreatedAtDesc(Long masterId);
    Optional<MasterEarning> findByRoyaltyPeriodId(Long royaltyPeriodId);
    List<MasterEarning> findAllByLocationId(Long locationId);
    boolean existsByLocationIdAndType(Long locationId, String type);
}
