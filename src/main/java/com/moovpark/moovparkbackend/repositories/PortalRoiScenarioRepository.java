package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PortalRoiScenario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PortalRoiScenarioRepository extends JpaRepository<PortalRoiScenario, Long> {
    List<PortalRoiScenario> findByInvestmentIdOrderByCreatedAtDesc(Integer investmentId);
    Optional<PortalRoiScenario> findByIdAndInvestmentId(Long id, Integer investmentId);
}
