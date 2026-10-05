package com.moovpark.moovparkbackend.repositories;

import com.moovpark.moovparkbackend.models.PointRewardRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PointRewardRuleRepository extends JpaRepository<PointRewardRule, Integer> {

    List<PointRewardRule> findByRootPartnerIdOrderByIdAsc(Integer rootPartnerId);

    /** Job: mọi luật đang bật, mọi cây. */
    List<PointRewardRule> findByEnabledTrueOrderByRootPartnerIdAscIdAsc();
}
