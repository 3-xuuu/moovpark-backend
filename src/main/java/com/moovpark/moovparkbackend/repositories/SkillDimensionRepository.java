package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.SkillDimension;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SkillDimensionRepository extends JpaRepository<SkillDimension, Integer> {

    List<SkillDimension> findByPartnerIdIsNullOrderBySortOrderAscIdAsc();

    List<SkillDimension> findByPartnerIdOrderBySortOrderAscIdAsc(Integer partnerId);

    Optional<SkillDimension> findByPartnerIdIsNullAndKey(String key);

    Optional<SkillDimension> findByPartnerIdAndKey(Integer partnerId, String key);
}
