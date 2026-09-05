package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PortalRoiAssumptionSet;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PortalRoiAssumptionRepository extends JpaRepository<PortalRoiAssumptionSet, Long> {
    Optional<PortalRoiAssumptionSet> findFirstByProductLineAndModelKeyAndCountryAndActiveTrueOrderByVersionDesc(
            String productLine, String modelKey, String country);
    List<PortalRoiAssumptionSet> findByProductLineAndActiveTrueOrderByModelKeyAscVersionDesc(String productLine);
}
