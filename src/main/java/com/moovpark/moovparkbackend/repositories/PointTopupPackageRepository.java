package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointTopupPackage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointTopupPackageRepository extends JpaRepository<PointTopupPackage, Integer> {

    List<PointTopupPackage> findByRootPartnerIdOrderBySortOrderAscIdAsc(Integer rootPartnerId);

    List<PointTopupPackage> findByRootPartnerIdAndActiveTrueOrderBySortOrderAscIdAsc(Integer rootPartnerId);
}
