package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.MasterLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MasterLocationRepository extends JpaRepository<MasterLocation, Long> {
    List<MasterLocation> findAllByMasterIdOrderByProvinceNumberAsc(Long masterId);
    List<MasterLocation> findAllByMasterIdIn(List<Long> masterIds);
    List<MasterLocation> findAllByPartnerId(Integer partnerId);
}
